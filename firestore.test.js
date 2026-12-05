const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

async function seedUsersAndPost() {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Coffee",
      username: "alice",
      bio: "Latte art",
      photoUri: "res://bobi_logo",
      privateAccount: false,
      online: true,
      lastSeenMs: Date.now() - 1000,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Espresso",
      username: "bob",
      bio: "Roaster",
      photoUri: "res://bobi_logo",
      privateAccount: false,
      online: true,
      lastSeenMs: Date.now() - 1000,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      caption: "Morning pour #coffee",
      mediaUri: "https://firebasestorage.googleapis.com/test.jpg",
      mediaType: "PHOTO",
      durationMs: 0,
      filterName: "Warm Coffee",
      tags: "#coffee",
      likesCount: 0,
      commentsCount: 0,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users: denied all reads and writes", async () => {
  await seedUsersAndPost();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Users & Private PII: owner create/update works; cross-user PII & shadow fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Coffee",
      username: "alice",
      bio: "",
      photoUri: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/",
      privateAccount: false,
      online: true,
      lastSeenMs: Date.now(),
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public query must include visibility == PUBLIC; unfiltered list fails
  await assertSucceeds(bob.collection("users").where("visibility", "==", "PUBLIC").get());
  await assertFails(bob.collection("users").get());

  // Cross-user PII read/write must fail
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ bio: "Hacked", updatedAt: pastDate(500) }));

  // Owner partial update works; immutable createdAt mutation or ghost field fails
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      bio: "Espresso lover",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(100),
    })
  );

  // Reject @DocumentId "id" key and tampered future timestamps
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      fullName: "Bob",
      username: "bob",
      bio: "",
      photoUri: "res://bobi_logo",
      privateAccount: false,
      online: true,
      lastSeenMs: Date.now(),
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob",
      username: "bob",
      bio: "",
      photoUri: "res://bobi_logo",
      privateAccount: false,
      online: true,
      lastSeenMs: Date.now(),
      visibility: "PUBLIC",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Posts, likes, saves, comments & user subcollections: aligned queries and counter guards", async () => {
  await seedUsersAndPost();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(1500);

  // Public feed query succeeds; unfiltered query fails
  await assertSucceeds(bob.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(bob.collection("posts").get());

  // Bob likes post_1 + saves post_1
  await assertSucceeds(
    bob.collection("users").doc(BOB_UID).collection("liked_posts").doc("post_1").set({
      userId: BOB_UID,
      postId: "post_1",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: now,
    })
  );
  // Arbitrary counter jump (+5) must fail
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      likesCount: 5,
      updatedAt: now,
    })
  );
  // Bob cannot edit Alice's caption
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      caption: "Hacked caption",
      updatedAt: now,
    })
  );

  // Bob creates comment and increments commentsCount by +1
  await assertSucceeds(
    bob.collection("posts").doc("post_1").collection("comments").doc("cmt_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      text: "Great shot!",
      likesCount: 0,
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("posts").doc("post_1").update({
      commentsCount: 1,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("posts").doc("post_1").collection("comments").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bob.collection("posts").doc("post_1").collection("comments").get());

  // Cross-user saved_posts read/write denied
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("saved_posts").doc("post_1").set({
      userId: ALICE_UID,
      postId: "post_1",
      createdAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("saved_posts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("saved_posts").get());
});

test("Stories, views, reactions, polls & highlights", async () => {
  await seedUsersAndPost();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(1500);

  await assertSucceeds(
    alice.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      mediaUri: "https://firebasestorage.googleapis.com/story.jpg",
      mediaType: "PHOTO",
      filterName: "Original",
      overlayJson: "{}",
      highlight: false,
      highlightTitle: "",
      expiresAtMs: Date.now() + 86400000,
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertFails(bob.collection("stories").get());

  // Bob marks story viewed
  await assertSucceeds(
    bob.collection("stories").doc("story_1").collection("views").doc(BOB_UID).set({
      storyId: "story_1",
      authorId: ALICE_UID,
      viewerId: BOB_UID,
      createdAt: now,
    })
  );
  // Alice lists her story viewers
  await assertSucceeds(
    alice.collection("stories").doc("story_1").collection("views").where("authorId", "==", ALICE_UID).get()
  );
  // Charlie cannot list Alice's story viewers
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(
    charlie.collection("stories").doc("story_1").collection("views").where("authorId", "==", ALICE_UID).get()
  );
});

test("Conversations & Messages: strict memberUids isolation", async () => {
  await seedUsersAndPost();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(1500);

  await assertSucceeds(
    alice.collection("conversations").doc("dm_alice_bob").set({
      group: false,
      title: "Bob Espresso",
      photoUri: "res://bobi_logo",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      mutedByUids: [],
      lastMessageText: "",
      lastMessageType: "",
      lastMessageSenderId: "",
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("conversations").doc("dm_alice_bob").collection("messages").doc("msg_1").set({
      conversationId: "dm_alice_bob",
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      type: "TEXT",
      text: "Hey Bob!",
      mediaUri: "",
      fileName: "",
      durationMs: 0,
      createdAt: now,
    })
  );

  // Queries scoped with memberUids succeed for Alice/Bob and fail for Charlie
  await assertSucceeds(
    bob.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("conversations").doc("dm_alice_bob").collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlie.collection("conversations").doc("dm_alice_bob").get());
  await assertFails(
    charlie.collection("conversations").doc("dm_alice_bob").collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
});

test("Call sessions & Live streams: terminal state lock and signaling bounds", async () => {
  await seedUsersAndPost();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(1500);

  await assertSucceeds(
    alice.collection("call_sessions").doc("call_1").set({
      conversationId: "dm_alice_bob",
      callerId: ALICE_UID,
      callerName: "Alice Coffee",
      callerPhotoUri: "res://bobi_logo",
      peerName: "Bob Espresso",
      peerPhotoUri: "res://bobi_logo",
      memberUids: [ALICE_UID, BOB_UID],
      video: true,
      group: false,
      status: "RINGING",
      offerSdp: "v=0...",
      answerSdp: "",
      callerIce: [],
      calleeIce: [],
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bob.collection("call_sessions").doc("call_1").update({
      status: "ACTIVE",
      answerSdp: "v=0-answer...",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bob.collection("call_sessions").doc("call_1").update({
      status: "COMPLETED",
      durationSec: 45,
      updatedAt: pastDate(500),
    })
  );
  // Terminal state lock: cannot reopen COMPLETED call
  await assertFails(
    alice.collection("call_sessions").doc("call_1").update({
      status: "ACTIVE",
      updatedAt: pastDate(100),
    })
  );
  // Charlie cannot read Alice/Bob call
  await assertFails(charlie.collection("call_sessions").doc("call_1").get());

  // Live stream create & end lock
  await assertSucceeds(
    alice.collection("live_streams").doc("live_1").set({
      hostId: ALICE_UID,
      title: "Latte Time",
      active: true,
      viewerCount: 1,
      coHostIds: [],
      invitedIds: [],
      recordedMediaUri: "",
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("live_streams").doc("live_1").update({
      active: false,
      recordedMediaUri: "res://bobi_logo",
      updatedAt: pastDate(500),
    })
  );
  // Ended live stream cannot be reopened
  await assertFails(
    alice.collection("live_streams").doc("live_1").update({
      active: true,
      updatedAt: pastDate(100),
    })
  );
});
