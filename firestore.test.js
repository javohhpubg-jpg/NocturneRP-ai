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

function sampleCharacter(userId, now) {
  return {
    userId,
    name: "Aziz",
    bio: "Tahlilchi va xotirjam suhbatdosh.",
    firstGreeting: "*Xonaga kirib joylashadi.* Salom, tayyormisiz?",
    personality: "Mantiqiy, bosiq, diqqatli.",
    scenario: "Kecha soat 21:00 da kutubxonada suhbat.",
    exampleDialogues: "User: Qalaysan?\nChar: Yaxshi, o‘zingiz-chi?",
    systemPrompt: "Javoblarni oxirigacha tugat.",
    tags: ["Male", "AI-assistant", "Introvert"],
    speakingStyle: "Tabiiy va xotirjam",
    tone: "Xotirjam",
    temperature: 0.85,
    createdAt: now,
    updatedAt: now,
  };
}

function samplePersona(userId, now) {
  return {
    userId,
    name: "Javohir",
    tags: ["Male", "Ambivert"],
    personality: "Qiziquvchan va ochiq suhbatdosh.",
    createdAt: now,
    updatedAt: now,
  };
}

function sampleMessage(userId, characterId, now) {
  return {
    userId,
    characterId,
    personaId: "persona_1",
    role: "model",
    content: "*Tabassum qiladi.* Xush kelibsiz.",
    status: "completed",
    greeting: true,
    timestampMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("characters").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("characters")
      .doc("char_1")
      .set(sampleCharacter(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("personas").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chats")
      .doc("char_1")
      .collection("messages")
      .get()
  );
});

test("Owner can create, update, list, and delete character with strict parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const charRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("characters")
    .doc("char_1");

  await assertSucceeds(charRef.set(sampleCharacter(ALICE_UID, now)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").get()
  );

  // Valid partial update
  await assertSucceeds(
    charRef.update({
      temperature: 1.2,
      bio: "Yangilangan qisqa tavsif.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject temperature out of bounds
  await assertFails(
    charRef.update({
      temperature: 2.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    charRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' field or ghost field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("characters")
      .doc("char_2")
      .set({ ...sampleCharacter(ALICE_UID, now), id: "char_2" })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("characters")
      .doc("char_3")
      .set(sampleCharacter(ALICE_UID, new Date(Date.now() + 60000)))
  );

  await assertSucceeds(charRef.delete());
});

test("Cross-user isolation blocks Bob from Alice's data", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("characters")
      .doc("char_1")
      .set(sampleCharacter(ALICE_UID, now));
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("personas")
      .doc("persona_1")
      .set(samplePersona(ALICE_UID, now));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("characters")
      .doc("char_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("characters")
      .doc("char_1")
      .update({ bio: "Hijack", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("personas").get()
  );
});

test("Owner can manage personas and chat messages with valid schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  const personaRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("personas")
    .doc("persona_1");
  await assertSucceeds(personaRef.set(samplePersona(ALICE_UID, now)));
  await assertSucceeds(
    personaRef.update({
      name: "Javohir Pro",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject >9 tags on persona
  await assertFails(
    personaRef.update({
      tags: ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const msgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("chats")
    .doc("char_1")
    .collection("messages")
    .doc("msg_1");
  await assertSucceeds(msgRef.set(sampleMessage(ALICE_UID, "char_1", now)));
  await assertSucceeds(
    msgRef.update({
      content: "Tahrirlangan xabar.",
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid role
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chats")
      .doc("char_1")
      .collection("messages")
      .doc("msg_bad")
      .set({ ...sampleMessage(ALICE_UID, "char_1", now), role: "system" })
  );
});
