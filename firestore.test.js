const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_123";
const BOB_UID = "bob_driver_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    defaultProviderId: "yt_music_morphe",
    autoMusicEnabled: true,
    weatherRecEnabled: true,
    timeRecEnabled: true,
    moodDetectionEnabled: true,
    learningEnabled: true,
    personalizationEnabled: true,
    bluetoothAutoPlay: true,
    allowAutoPlaylistSwitch: false,
    initialVolumePercent: 65,
    weightPreference: 35,
    weightMood: 30,
    weightTime: 20,
    weightWeather: 15,
    manualLocationName: "Jakarta",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write synced music profiles or genres", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("musicSync").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("musicSync")
      .doc("profile")
      .set(validProfilePayload(ALICE_UID, past))
  );
});

test("Owner can create, read, and partially update musicSync profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("musicSync")
    .doc("profile");

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID, created)));
  await assertSucceeds(profileRef.get());

  // Partial update mirroring CloudSyncRepository
  await assertSucceeds(
    profileRef.update({
      defaultProviderId: "spotify",
      initialVolumePercent: 80,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's music data", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("musicSync")
      .doc("profile")
      .set(validProfilePayload(ALICE_UID, past));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("musicSync")
      .doc("profile")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("genrePrefs")
      .doc("MORNING_acoustic")
      .set({
        userId: ALICE_UID,
        genre: "Acoustic",
        timeSlot: "MORNING",
        affinityScore: 95,
        playCount: 3,
        skipCount: 0,
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Owner can create and list genrePrefs, playlistPrefs, and immutable listeningHistory", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("genrePrefs")
      .doc("MORNING_acoustic")
      .set({
        userId: ALICE_UID,
        genre: "Acoustic",
        timeSlot: "MORNING",
        affinityScore: 74.0,
        playCount: 2,
        skipCount: 0,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("genrePrefs").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlistPrefs")
      .doc("pl_rainy_chill")
      .set({
        userId: ALICE_UID,
        title: "Rainy Afternoon Chill Acoustic",
        providerId: "yt_music_morphe",
        deepLinkUri: "https://music.youtube.com/search?q=chill+acoustic",
        genre: "Chill Acoustic",
        mood: "RAINY_DAY",
        playCount: 1,
        favorite: true,
        createdAt: past,
        updatedAt: past,
      })
  );

  const histRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("listeningHistory")
    .doc("hist_1");

  await assertSucceeds(
    histRef.set({
      userId: ALICE_UID,
      trackTitle: "Morning Acoustic Drive",
      artist: "YouTube Music Morphe",
      genre: "Acoustic",
      mood: "HAPPY",
      timeSlot: "MORNING",
      weatherCondition: "CLEAR",
      providerId: "yt_music_morphe",
      skipped: false,
      playedAtEpochMs: Date.now() - 5000,
      createdAt: past,
    })
  );

  // Listening history entries are immutable (update denied)
  await assertFails(histRef.update({ skipped: true }));

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("genrePrefs")
      .doc("EVENING_jazz")
      .set({
        userId: ALICE_UID,
        genre: "Jazz",
        timeSlot: "EVENING",
        affinityScore: 80.0,
        playCount: 1,
        skipCount: 0,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});
