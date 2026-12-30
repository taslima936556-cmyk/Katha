package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ScriptDirectorRepository
import com.example.audio.EmotionalTtsEngine
import com.example.audio.ProceduralSoundEngine
import com.example.data.FirestoreProjectRepository
import com.example.model.BackgroundMusicMood
import com.example.model.CharacterEmotion
import com.example.model.DialogueScene
import com.example.model.QuickScriptTemplate
import com.example.model.SoundEffectCue
import com.example.model.StageEnvironment
import com.example.model.VideoProject
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.example.video.Mp4VideoExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "KathaViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Generating(val statusMessage: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(val projects: List<VideoProject>) : ProjectsUiState
    data class Error(val message: String) : ProjectsUiState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float) : ExportUiState
    data class Done(val uri: Uri) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class StudioDraftState(
    val title: String = "",
    val script: String = "",
    val defaultStage: StageEnvironment = StageEnvironment.STUDIO,
    val preferredMood: BackgroundMusicMood? = null,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.HINDI
)

data class PlayerState(
    val project: VideoProject? = null,
    val currentSceneIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isSpeaking: Boolean = false,
    val wordPulseTick: Int = 0,
    val musicVolume: Float = 0.34f,
    val sfxVolume: Float = 0.72f,
    val voiceVolume: Float = 1.0f
)

enum class MainTab { STUDIO, PROJECTS, VOICES }

class KathaViewModel(
    private val appContext: Context,
    private val projectRepository: FirestoreProjectRepository,
    private val currentUserId: String,
    userDisplayName: String,
    userPhotoUrl: String?
) : ViewModel() {
    private val directorRepo = ScriptDirectorRepository()
    private val ttsEngine = EmotionalTtsEngine(appContext)
    private val soundEngine = ProceduralSoundEngine()

    private val _activeTab = MutableStateFlow(MainTab.STUDIO)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _draft = MutableStateFlow(StudioDraftState())
    val draft: StateFlow<StudioDraftState> = _draft.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _isPlayerOpen = MutableStateFlow(false)
    val isPlayerOpen: StateFlow<Boolean> = _isPlayerOpen.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var sceneAdvanceJob: Job? = null

    val projectsState: StateFlow<ProjectsUiState> = projectRepository.observeProjects(currentUserId)
        .map<List<VideoProject>, ProjectsUiState> { ProjectsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(ProjectsUiState.Error(rootError.message ?: "Failed to load saved videos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ProjectsUiState.Loading
        )

    init {
        viewModelScope.launch {
            projectRepository.ensureUserProfile(userDisplayName, userPhotoUrl)
        }
        viewModelScope.launch {
            ttsEngine.state.collect { ttsState ->
                _playerState.value = _playerState.value.copy(
                    isSpeaking = ttsState.isSpeaking,
                    wordPulseTick = ttsState.wordPulseTick
                )
            }
        }
    }

    fun selectTab(tab: MainTab) {
        if (tab != MainTab.VOICES) {
            soundEngine.stopMusic()
        }
        _activeTab.value = tab
    }

    fun updateDraftTitle(title: String) {
        _draft.value = _draft.value.copy(title = title)
    }

    fun updateDraftScript(script: String) {
        _draft.value = _draft.value.copy(script = script)
        if (_generationState.value is GenerationUiState.Error) {
            _generationState.value = GenerationUiState.Idle
        }
    }

    fun updateDraftStage(stage: StageEnvironment) {
        _draft.value = _draft.value.copy(defaultStage = stage)
    }

    fun updateDraftMood(mood: BackgroundMusicMood?) {
        _draft.value = _draft.value.copy(preferredMood = mood)
    }

    fun updateDraftLanguage(language: VoiceLanguage) {
        _draft.value = _draft.value.copy(voiceLanguage = language)
    }

    fun applyQuickTemplate(template: QuickScriptTemplate) {
        _draft.value = StudioDraftState(
            title = template.title,
            script = template.script,
            defaultStage = template.stage,
            preferredMood = template.mood,
            voiceLanguage = template.language
        )
        _generationState.value = GenerationUiState.Idle
    }

    fun clearGenerationError() {
        _generationState.value = GenerationUiState.Idle
    }

    fun clearSyncError() {
        _syncError.value = null
    }

    fun generate3DVideo() {
        val currentDraft = _draft.value
        if (currentDraft.script.isBlank()) {
            _generationState.value = GenerationUiState.Error("Please enter a video script first.")
            return
        }
        if (_generationState.value is GenerationUiState.Generating) return

        viewModelScope.launch {
            _generationState.value = GenerationUiState.Generating("Understanding characters & emotions…")
            try {
                val project = directorRepo.directScript(
                    rawScript = currentDraft.script,
                    preferredTitle = currentDraft.title,
                    defaultStage = currentDraft.defaultStage,
                    preferredMood = currentDraft.preferredMood,
                    voiceLanguage = currentDraft.voiceLanguage,
                    onStreamProgress = { msg ->
                        _generationState.value = GenerationUiState.Generating(msg)
                    }
                )
                val saveResult = projectRepository.createProject(project)
                val projectToOpen = saveResult.getOrElse { err ->
                    _syncError.value = err.localizedMessage ?: "Saved locally for playback; cloud sync failed."
                    project
                }
                _generationState.value = GenerationUiState.Idle
                openProjectPlayer(projectToOpen, autoPlay = true)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script direction timed out", e)
                _generationState.value = GenerationUiState.Error("AI direction timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate 3D video storyboard", e)
                _generationState.value = GenerationUiState.Error(
                    e.localizedMessage ?: "Failed to direct script. Please try again."
                )
            }
        }
    }

    fun openProjectPlayer(project: VideoProject, autoPlay: Boolean = false) {
        stopPlaybackInternal()
        _exportState.value = ExportUiState.Idle
        _playerState.value = _playerState.value.copy(
            project = project,
            currentSceneIndex = 0,
            isPlaying = autoPlay
        )
        _isPlayerOpen.value = true
        if (autoPlay) {
            playCurrentScene(project, 0)
        }
    }

    fun closePlayer() {
        stopPlaybackInternal()
        _isPlayerOpen.value = false
    }

    fun togglePlayPause() {
        val state = _playerState.value
        val project = state.project ?: return
        if (state.isPlaying) {
            stopPlaybackInternal()
            _playerState.value = _playerState.value.copy(isPlaying = false)
        } else {
            _playerState.value = _playerState.value.copy(isPlaying = true)
            playCurrentScene(project, state.currentSceneIndex)
        }
    }

    fun jumpToScene(index: Int) {
        val state = _playerState.value
        val project = state.project ?: return
        val clamped = index.coerceIn(0, (project.scenes.size - 1).coerceAtLeast(0))
        _playerState.value = state.copy(currentSceneIndex = clamped)
        if (state.isPlaying) {
            playCurrentScene(project, clamped)
        } else {
            ttsEngine.stop()
        }
    }

    fun nextScene() {
        val project = _playerState.value.project ?: return
        val next = (_playerState.value.currentSceneIndex + 1) % project.scenes.size
        jumpToScene(next)
    }

    fun prevScene() {
        val project = _playerState.value.project ?: return
        val prev = (_playerState.value.currentSceneIndex - 1 + project.scenes.size) % project.scenes.size
        jumpToScene(prev)
    }

    private fun playCurrentScene(project: VideoProject, index: Int) {
        sceneAdvanceJob?.cancel()
        val scene = project.scenes.getOrNull(index) ?: return
        val character = project.characters.firstOrNull { it.id == scene.speakerId }
            ?: project.characters.firstOrNull()
        val voiceProfile = character?.voiceProfile ?: VoiceProfile.NARRATOR_WARM

        soundEngine.setMusicVolume(_playerState.value.musicVolume)
        soundEngine.setSfxVolume(_playerState.value.sfxVolume)
        soundEngine.startMusic(project.musicMood)
        if (scene.sfxCue != SoundEffectCue.NONE) {
            soundEngine.playSfx(scene.sfxCue)
        }

        ttsEngine.setVolume(_playerState.value.voiceVolume)
        var advanced = false
        ttsEngine.speakDialogue(
            text = scene.dialogue,
            emotion = scene.emotion,
            voiceProfile = voiceProfile,
            language = project.voiceLanguage,
            onComplete = {
                if (!advanced) {
                    advanced = true
                    advanceAfterDelay(project, index, delayMs = 650L)
                }
            }
        )

        sceneAdvanceJob = viewModelScope.launch {
            val maxWaitMs = (scene.durationSec.coerceIn(3f, 12f) * 1000L).toLong() + 3_500L
            delay(maxWaitMs)
            if (!advanced && _playerState.value.isPlaying && _playerState.value.currentSceneIndex == index) {
                advanced = true
                advanceAfterDelay(project, index, delayMs = 150L)
            }
        }
    }

    private fun advanceAfterDelay(project: VideoProject, completedIndex: Int, delayMs: Long) {
        sceneAdvanceJob?.cancel()
        sceneAdvanceJob = viewModelScope.launch {
            delay(delayMs)
            if (!_playerState.value.isPlaying) return@launch
            if (completedIndex + 1 < project.scenes.size) {
                val nextIdx = completedIndex + 1
                _playerState.value = _playerState.value.copy(currentSceneIndex = nextIdx)
                playCurrentScene(project, nextIdx)
            } else {
                stopPlaybackInternal()
                _playerState.value = _playerState.value.copy(isPlaying = false, currentSceneIndex = 0)
            }
        }
    }

    fun setMusicVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        soundEngine.setMusicVolume(v)
        _playerState.value = _playerState.value.copy(musicVolume = v)
    }

    fun setSfxVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        soundEngine.setSfxVolume(v)
        _playerState.value = _playerState.value.copy(sfxVolume = v)
    }

    fun setVoiceVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        ttsEngine.setVolume(v)
        _playerState.value = _playerState.value.copy(voiceVolume = v)
    }

    fun updateScene(updatedScene: DialogueScene) {
        val project = _playerState.value.project ?: return
        val newScenes = project.scenes.map { if (it.id == updatedScene.id) updatedScene else it }
        val updatedProject = project.copy(scenes = newScenes)
        _playerState.value = _playerState.value.copy(project = updatedProject)
        viewModelScope.launch {
            projectRepository.updateProject(updatedProject).onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Failed to sync scene changes."
            }
        }
    }

    fun updateProjectMusicMood(mood: BackgroundMusicMood) {
        val project = _playerState.value.project ?: return
        val updatedProject = project.copy(musicMood = mood)
        _playerState.value = _playerState.value.copy(project = updatedProject)
        if (_playerState.value.isPlaying) {
            soundEngine.startMusic(mood)
        }
        viewModelScope.launch {
            projectRepository.updateProject(updatedProject).onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Failed to sync music mood."
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId).onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Failed to delete project."
            }
            if (_playerState.value.project?.id == projectId) {
                closePlayer()
            }
        }
    }

    fun exportCurrentProject() {
        val project = _playerState.value.project ?: return
        if (_exportState.value is ExportUiState.Exporting) return

        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0f)
            val result = Mp4VideoExporter.exportProjectToGallery(
                context = appContext,
                project = project,
                onProgress = { progress ->
                    _exportState.value = ExportUiState.Exporting(progress)
                }
            )
            result.fold(
                onSuccess = { uri ->
                    _exportState.value = ExportUiState.Done(uri)
                },
                onFailure = { err ->
                    Log.e(TAG, "MP4 export failed", err)
                    _exportState.value = ExportUiState.Error(
                        err.localizedMessage ?: "Export failed. Please try again."
                    )
                }
            )
        }
    }

    fun previewEmotionVoice(
        sampleText: String,
        emotion: CharacterEmotion,
        profile: VoiceProfile,
        language: VoiceLanguage
    ) {
        ttsEngine.setVolume(1.0f)
        ttsEngine.speakDialogue(sampleText, emotion, profile, language)
    }

    fun previewMusicMood(mood: BackgroundMusicMood) {
        soundEngine.setMusicVolume(0.45f)
        soundEngine.startMusic(mood)
    }

    fun previewSfx(cue: SoundEffectCue) {
        soundEngine.setSfxVolume(0.85f)
        soundEngine.playSfx(cue)
    }

    fun stopAllAudio() {
        stopPlaybackInternal()
    }

    private fun stopPlaybackInternal() {
        sceneAdvanceJob?.cancel()
        sceneAdvanceJob = null
        ttsEngine.stop()
        soundEngine.stopMusic()
    }

    override fun onCleared() {
        super.onCleared()
        stopPlaybackInternal()
        ttsEngine.release()
        soundEngine.release()
    }
}
