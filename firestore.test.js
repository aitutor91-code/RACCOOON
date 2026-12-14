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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("invites").doc("CPH-123456").get());
});

test("User profile: owner create/update succeeds; cross-user and extra keys fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(8000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      ephemeralHandle: "amber-lynx-482",
      safetyFingerprint: "4F9A:C201:8E7B:11D4",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      ephemeralHandle: "cobalt-fox-901",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ ephemeralHandle: "hijacked" }));

  // Shadow field denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Room creation, invite lookup, remote peer join, and sealed envelopes succeed", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(10000);

  // Alice creates invite + room
  await assertSucceeds(
    alice.collection("invites").doc("CPH-7X92K4").set({
      roomId: "room_01",
      creatorUid: ALICE_UID,
      title: "Direct Line",
      mood: "PRIVATE_DM",
      createdAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("rooms").doc("room_01").set({
      title: "Direct Line",
      mood: "PRIVATE_DM",
      dmTone: "DARK_SLATE",
      inviteCode: "CPH-7X92K4",
      creatorUid: ALICE_UID,
      memberUids: [ALICE_UID],
      memberHandles: ["amber-lynx-482"],
      epochNumber: 1,
      epochKeyHash: "A1B2C3D4E5F6",
      burnTtlSeconds: 0,
      locked: false,
      lastPreview: "Sealed channel ready",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invite list query is blocked (anti-scraping), but direct get by exact code succeeds
  await assertFails(bob.collection("invites").get());
  await assertSucceeds(bob.collection("invites").doc("CPH-7X92K4").get());

  // Bob joins room via valid invite
  await assertSucceeds(
    bob.collection("rooms").doc("room_01").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberHandles: ["amber-lynx-482", "obsidian-wren-73"],
      epochNumber: 2,
      epochKeyHash: "F6E5D4C3B2A1",
      updatedAt: pastDate(2000),
    })
  );

  // Bob lists his rooms with aligned array-contains query
  await assertSucceeds(bob.collection("rooms").where("memberUids", "array-contains", BOB_UID).get());
  // Unfiltered rooms list fails
  await assertFails(bob.collection("rooms").get());

  // Bob sends sealed envelope into room_01
  await assertSucceeds(
    bob.collection("rooms").doc("room_01").collection("envelopes").doc("env_01").set({
      roomId: "room_01",
      senderUid: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      ephemeralRoutingToken: "rtk_1234567890ab",
      timestampBucket: "2026-12-14T08:00Z (±15m)",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      ciphertextBase64: "YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXo=",
      payloadByteCount: 256,
      expiresAtMs: 0,
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );

  // Alice lists envelopes with aligned memberUids query
  await assertSucceeds(
    alice.collection("rooms").doc("room_01").collection("envelopes")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Non-member Charlie cannot read or write envelopes
  await assertFails(
    charlie.collection("rooms").doc("room_01").collection("envelopes").doc("env_01").get()
  );
  await assertFails(
    charlie.collection("rooms").doc("room_01").collection("envelopes").doc("env_02").set({
      roomId: "room_01",
      senderUid: CHARLIE_UID,
      memberUids: [CHARLIE_UID],
      ephemeralRoutingToken: "rtk_evil00000000",
      timestampBucket: "2026-12-14T08:00Z (±15m)",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      ciphertextBase64: "YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXo=",
      payloadByteCount: 64,
      expiresAtMs: 0,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Call signaling enforces member auth and terminal state lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc("room_call").set({
      title: "Call Room",
      mood: "PRIVATE_DM",
      dmTone: "DARK_SLATE",
      inviteCode: "CPH-CALL01",
      creatorUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberHandles: ["alice-1", "bob-2"],
      epochNumber: 1,
      epochKeyHash: "AABBCCDDEEFF",
      burnTtlSeconds: 0,
      locked: false,
      lastPreview: "",
      createdAt: created,
      updatedAt: created,
    });
  });

  await assertSucceeds(
    alice.collection("rooms").doc("room_call").collection("calls").doc("call_1").set({
      roomId: "room_call",
      callerUid: ALICE_UID,
      callerHandle: "alice-1",
      calleeUid: "",
      memberUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      sdpOffer: "v=0\r\no=ciphera",
      sdpAnswer: "",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Bob answers call
  await assertSucceeds(
    bob.collection("rooms").doc("room_call").collection("calls").doc("call_1").update({
      status: "ACTIVE",
      calleeUid: BOB_UID,
      sdpAnswer: "v=0\r\na=answer",
      updatedAt: pastDate(2000),
    })
  );

  // Alice ends call
  await assertSucceeds(
    alice.collection("rooms").doc("room_call").collection("calls").doc("call_1").update({
      status: "ENDED",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: cannot reopen ENDED call
  await assertFails(
    bob.collection("rooms").doc("room_call").collection("calls").doc("call_1").update({
      status: "ACTIVE",
      updatedAt: pastDate(500),
    })
  );
});
