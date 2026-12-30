package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BackgroundMusicMood
import com.example.model.CameraMotion
import com.example.model.CharacterEmotion
import com.example.model.DialogueScene
import com.example.model.SoundEffectCue
import com.example.model.StageEnvironment
import com.example.model.VideoCharacter
import com.example.model.VideoProject
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FirestoreProjectDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val rawScript: String = "",
    val musicMood: String = BackgroundMusicMood.WARM_ACOUSTIC.name,
    val voiceLanguage: String = VoiceLanguage.HINDI.name,
    val defaultStage: String = StageEnvironment.STUDIO.name,
    val characters: List<Map<String, Any?>> = emptyList(),
    val scenes: List<Map<String, Any?>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreProjectRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun ensureUserProfile(displayName: String, photoUrl: String?): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank { "Creator" }.take(80)
            val safePhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) updates["photoUrl"] = safePhoto
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) payload["photoUrl"] = safePhoto
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<VideoProject>> = flow {
        require(userId.isNotBlank()) { "Cannot observe projects without an authenticated userId." }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val dto = doc.toObject(
                            FirestoreProjectDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        dto?.toDomain()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProject(project: VideoProject): Result<VideoProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(project.id)
            val docRef = db.collection("users").document(uid).collection("projects").document(safeId)
            docPath = docRef.path

            val cleanProject = project.copy(id = docRef.id)
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanProject.title.trim().ifBlank { "My 3D Story" }.take(120),
                "rawScript" to cleanProject.rawScript.trim().ifBlank { "Story" }.take(8000),
                "musicMood" to cleanProject.musicMood.name,
                "voiceLanguage" to cleanProject.voiceLanguage.name,
                "defaultStage" to cleanProject.defaultStage.name,
                "characters" to cleanProject.characters.take(10).map { it.toFirestoreMap() },
                "scenes" to cleanProject.scenes.take(30).map { it.toFirestoreMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(cleanProject)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: VideoProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "Project ID must not be blank for update." }
            val docRef = db.collection("users").document(uid).collection("projects").document(project.id)
            docPath = docRef.path

            val updates = mapOf(
                "title" to project.title.trim().ifBlank { "My 3D Story" }.take(120),
                "rawScript" to project.rawScript.trim().ifBlank { "Story" }.take(8000),
                "musicMood" to project.musicMood.name,
                "voiceLanguage" to project.voiceLanguage.name,
                "defaultStage" to project.defaultStage.name,
                "characters" to project.characters.take(10).map { it.toFirestoreMap() },
                "scenes" to project.scenes.take(30).map { it.toFirestoreMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank for delete." }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return cleaned.ifBlank { "proj_${System.currentTimeMillis()}" }
    }

    private fun VideoCharacter.toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name.take(60),
        "role" to role.take(60),
        "voiceProfile" to voiceProfile.name,
        "primaryColorHex" to primaryColorHex,
        "secondaryColorHex" to secondaryColorHex,
        "skinToneHex" to skinToneHex,
        "hairStyle" to hairStyle
    )

    private fun DialogueScene.toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "index" to index.toLong(),
        "title" to title.take(80),
        "speakerId" to speakerId,
        "speakerName" to speakerName.take(60),
        "dialogue" to dialogue.take(600),
        "emotion" to emotion.name,
        "cameraMotion" to cameraMotion.name,
        "stage" to stage.name,
        "sfxCue" to sfxCue.name,
        "stageAction" to stageAction.take(120),
        "durationSec" to durationSec.toDouble()
    )

    private fun FirestoreProjectDto.toDomain(): VideoProject {
        val mappedChars = characters.mapIndexed { idx, map ->
            VideoCharacter(
                id = (map["id"] as? String) ?: "char_${idx + 1}",
                name = (map["name"] as? String) ?: "Speaker ${idx + 1}",
                role = (map["role"] as? String) ?: "Lead",
                voiceProfile = VoiceProfile.fromName((map["voiceProfile"] as? String) ?: "NARRATOR_WARM"),
                primaryColorHex = (map["primaryColorHex"] as? Number)?.toLong() ?: 0xFFFFAE33L,
                secondaryColorHex = (map["secondaryColorHex"] as? Number)?.toLong() ?: 0xFF2DE2E6L,
                skinToneHex = (map["skinToneHex"] as? Number)?.toLong() ?: 0xFFE8B994L,
                hairStyle = (map["hairStyle"] as? String) ?: "CLASSIC"
            )
        }
        val mappedScenes = scenes.mapIndexed { idx, map ->
            DialogueScene(
                id = (map["id"] as? String) ?: "scene_${idx + 1}",
                index = (map["index"] as? Number)?.toInt() ?: idx,
                title = (map["title"] as? String) ?: "Scene ${idx + 1}",
                speakerId = (map["speakerId"] as? String) ?: mappedChars.firstOrNull()?.id.orEmpty(),
                speakerName = (map["speakerName"] as? String) ?: "Speaker",
                dialogue = (map["dialogue"] as? String) ?: "",
                emotion = CharacterEmotion.fromName((map["emotion"] as? String) ?: "CALM"),
                cameraMotion = CameraMotion.fromName((map["cameraMotion"] as? String) ?: "SLOW_ZOOM_IN"),
                stage = StageEnvironment.fromName((map["stage"] as? String) ?: defaultStage),
                sfxCue = SoundEffectCue.fromName((map["sfxCue"] as? String) ?: "NONE"),
                stageAction = (map["stageAction"] as? String) ?: "Speaking",
                durationSec = (map["durationSec"] as? Number)?.toFloat() ?: 4.5f
            )
        }

        val createdMillis = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
        return VideoProject(
            id = id,
            title = title.ifBlank { "Untitled Story" },
            rawScript = rawScript,
            musicMood = BackgroundMusicMood.fromName(musicMood),
            voiceLanguage = VoiceLanguage.fromName(voiceLanguage),
            defaultStage = StageEnvironment.fromName(defaultStage),
            characters = mappedChars,
            scenes = mappedScenes,
            createdAtMillis = createdMillis
        )
    }
}
