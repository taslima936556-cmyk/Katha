const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "City Mystery",
    rawScript: "Aarav (excited): Dekho wo roshni!",
    musicMood: "SUSPENSE_DRONE",
    voiceLanguage: "HINDI",
    defaultStage: "CITY_ROOFTOP",
    characters: [
      {
        id: "char_1",
        name: "Aarav",
        role: "Hero",
        voiceProfile: "HERO_MALE",
        primaryColorHex: 0xffae33,
        secondaryColorHex: 0x2de2e6,
        skinToneHex: 0xe8b994,
        hairStyle: "CLASSIC",
      },
    ],
    scenes: [
      {
        id: "scene_1",
        index: 0,
        title: "Opening Hook",
        speakerId: "char_1",
        speakerName: "Aarav",
        dialogue: "Dekho wo roshni!",
        emotion: "EXCITED",
        cameraMotion: "SLOW_ZOOM_IN",
        stage: "CITY_ROOFTOP",
        sfxCue: "WHOOSH",
        stageAction: "Points upward",
        durationSec: 4.0,
      },
    ],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write profiles or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Owner can create, read, list, partially update, and delete own project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_1");

  await assertSucceeds(ref.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Partial update preserving userId and createdAt
  await assertSucceeds(
    ref.update({
      title: "City Mystery Final",
      musicMood: "CINEMATIC_EPIC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user reads, lists, updates, and deletes are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb
    .collection("users")
    .doc(BOB_UID)
    .collection("projects")
    .doc("bob_proj");

  await assertFails(bobRef.get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").get()
  );
  await assertFails(
    bobRef.update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(bobRef.delete());
});

test("Shadow fields, @DocumentId 'id', future timestamps, and immutable mutations are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects");

  // Extra ghost field
  await assertFails(
    projectsCol.doc("proj_ghost").set(
      validProjectPayload(ALICE_UID, { isAdmin: true })
    )
  );

  // Stored 'id' field violates @DocumentId contract
  await assertFails(
    projectsCol.doc("proj_id").set(
      validProjectPayload(ALICE_UID, { id: "proj_id" })
    )
  );

  // Future timestamp rejected
  await assertFails(
    projectsCol.doc("proj_future").set(
      validProjectPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Create valid doc then attempt mutating createdAt or userId
  await assertSucceeds(
    projectsCol.doc("proj_ok").set(validProjectPayload(ALICE_UID))
  );
  await assertFails(
    projectsCol.doc("proj_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    projectsCol.doc("proj_ok").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    projectsCol.doc("proj_ok").update({
      musicMood: "INVALID_MOOD",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("User profile isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Creator",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
