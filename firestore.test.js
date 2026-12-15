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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, name = "Aarav", discoverable = true) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    userIdTag: "@QU_" + uid.substring(0, 6).toUpperCase(),
    displayName: name,
    age: 24,
    bio: "Coffee, Pride, and late-night music.",
    lookingFor: "Dates",
    playRole: "Versatile",
    initials: name.substring(0, 2).toUpperCase(),
    gradientIndex: 0,
    online: true,
    discoverable,
    createdAt: now,
    updatedAt: now,
  };
}

function validUserSettingsPayload(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    unitSystem: "km",
    themeMode: "dark",
    hiddenUserIds: [],
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("profiles").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("taps").where("fromUid", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("chats").where("participants", "array-contains", ALICE_UID).get());
});

test("Profiles: owner create, partial update, discoverable list succeed; ghost fields & cross-user writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      displayName: "Aarav K",
      online: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Filtered discoverable list succeeds, unfiltered list fails
  await assertSucceeds(bobDb.collection("profiles").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("profiles").get());

  // Cross-user mutation rejected
  await assertFails(bobDb.collection("profiles").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 500) }));

  // Underage & ghost field rejected
  await assertFails(bobDb.collection("profiles").doc(BOB_UID).set({ ...validProfilePayload(BOB_UID), age: 17 }));
  await assertFails(bobDb.collection("profiles").doc(BOB_UID).set({ ...validProfilePayload(BOB_UID), isAdmin: true }));
  await assertFails(bobDb.collection("profiles").doc(BOB_UID).set({ ...validProfilePayload(BOB_UID), id: BOB_UID }));
});

test("Users & Secret Space: strict owner-only isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserSettingsPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      secretPin: "1234",
      unitSystem: "m",
      otpEmail: "alice@example.com",
      otpSalt: "a1b2c3d4",
      otpHash: "e5f6a7b8c9d0",
      otpExpiresAt: new Date(Date.now() + 600000),
      otpAttempts: 0,
      otpLastSentAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      emailVerified: true,
      verifiedEmail: "alice@example.com",
      otpAttempts: 0,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Secret photo create & list by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("secret_photos").doc("photo_1").set({
      userId: ALICE_UID,
      imageData: "data:image/jpeg;base64,ABC1234567890",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("secret_photos").get());

  // Owner cannot exceed max otpAttempts (10)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      otpAttempts: 11,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob cannot read or write Alice's settings, OTP fields, or secret photos
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      emailVerified: true,
      verifiedEmail: "bob@example.com",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("secret_photos").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("secret_photos").doc("photo_2").set({
      userId: BOB_UID,
      imageData: "data:image/jpeg;base64,HACK123456789",
      createdAt: new Date(Date.now() - 500),
    })
  );
});

test("Taps: create, list sent/incoming, delete; prevents self-tap, spoofing, and reading others taps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(bobDb.collection("profiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob")));

  const tapId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("taps").doc(tapId).set({
      fromUid: ALICE_UID,
      fromName: "Aarav",
      toUid: BOB_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can list sent taps; Bob can list incoming taps; Charlie cannot list either
  await assertSucceeds(aliceDb.collection("taps").where("fromUid", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("taps").where("toUid", "==", BOB_UID).get());
  await assertFails(charlieDb.collection("taps").get());
  await assertFails(charlieDb.collection("taps").doc(tapId).get());

  // Self-tap and nonexistent target fail
  await assertFails(
    aliceDb.collection("taps").doc(`${ALICE_UID}_${ALICE_UID}`).set({
      fromUid: ALICE_UID,
      fromName: "Aarav",
      toUid: ALICE_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("taps").doc(`${ALICE_UID}_ghost_user`).set({
      fromUid: ALICE_UID,
      fromName: "Aarav",
      toUid: "ghost_user",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can delete her tap
  await assertSucceeds(aliceDb.collection("taps").doc(tapId).delete());
});

test("Chats & Messages: atomic batch create, participant isolation, and message queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const participants = [ALICE_UID, BOB_UID].sort();
  const chatId = participants.join("_");
  const now = new Date(Date.now() - 1000);

  const batch = aliceDb.batch();
  const chatRef = aliceDb.collection("chats").doc(chatId);
  const msgRef = chatRef.collection("messages").doc("msg_1");
  batch.set(chatRef, {
    participants,
    lastMessage: "Hey there!",
    lastSenderUid: ALICE_UID,
    createdAt: now,
    lastUpdated: now,
  });
  batch.set(msgRef, {
    participants,
    senderUid: ALICE_UID,
    recipientUid: BOB_UID,
    msgType: "text",
    text: "Hey there!",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Bob can read chat room and messages via participant filter
  await assertSucceeds(bobDb.collection("chats").where("participants", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").where("participants", "array-contains", BOB_UID).get()
  );

  // Charlie cannot read or write to Alice-Bob chat
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").get());
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").where("participants", "array-contains", ALICE_UID).get()
  );
  const charlieSnap = await assertSucceeds(
    charlieDb.collection("chats").doc(chatId).collection("messages").where("participants", "array-contains", CHARLIE_UID).get()
  );
  if (charlieSnap.size !== 0) {
    throw new Error("Expected 0 messages for non-participant Charlie");
  }
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_2").set({
      participants,
      senderUid: CHARLIE_UID,
      recipientUid: BOB_UID,
      msgType: "text",
      text: "Intruder",
      createdAt: now,
    })
  );
});
