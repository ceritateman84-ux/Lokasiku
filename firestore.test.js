const fs = require('node:fs');
const test = require('node:test');
const assert = require('node:assert/strict');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-no-project';
const DATABASE_ID = 'ai-studio-android-lokasiku-b0f8398d-39e1-42de-8224-1bbc3197e345';

const ALICE = 'alice_uid_001';
const BOB = 'bob_uid_002';
const CHARLIE = 'charlie_uid_003';
const ALICE_PHONE = '628120000111';
const BOB_PHONE = '628120000222';
const CHARLIE_PHONE = '628120000333';

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function makeProfile(uid, name, phone, friendUids = []) {
  return {
    userId: uid,
    name,
    phoneNormalized: phone,
    phoneDisplay: '+' + phone,
    avatarEmoji: '🧑',
    statusNote: 'Siap',
    sharingEnabled: true,
    bgConsent24h: true,
    friendUids,
    latitude: -6.9175,
    longitude: 107.6191,
    accuracyMeters: 12.5,
    speedMps: 0.0,
    batteryPercent: 88,
    charging: false,
    online: true,
    sosActive: false,
    sosMessage: '',
    createdAt: pastDate(5000),
    updatedAt: pastDate(2000),
  };
}

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: '127.0.0.1',
      port: 8085,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
    },
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

function dbFor(uid) {
  return testEnv.authenticatedContext(uid).firestore(DATABASE_ID);
}

function anonDb() {
  return testEnv.unauthenticatedContext().firestore(DATABASE_ID);
}

test('unauthenticated read/write denied on all collections', async () => {
  const db = anonDb();
  await assertFails(db.doc(`users/${ALICE}`).get());
  await assertFails(db.doc(`users/${ALICE}`).set(makeProfile(ALICE, 'Alice', ALICE_PHONE)));
  await assertFails(db.doc(`friend_invites/${ALICE}_${BOB_PHONE}`).get());
  await assertFails(db.doc(`activity_feed/evt_1`).get());
});

test('owner creates and updates own profile; invalid payloads rejected', async () => {
  const aliceDb = dbFor(ALICE);
  await assertSucceeds(aliceDb.doc(`users/${ALICE}`).set(makeProfile(ALICE, 'Alice', ALICE_PHONE)));

  // Reject ghost id field
  await assertFails(
    dbFor(BOB).doc(`users/${BOB}`).set({ ...makeProfile(BOB, 'Bob', BOB_PHONE), id: BOB })
  );

  // Reject future timestamp
  await assertFails(
    dbFor(BOB).doc(`users/${BOB}`).set({
      ...makeProfile(BOB, 'Bob', BOB_PHONE),
      createdAt: new Date(Date.now() + 600_000),
    })
  );

  // Reject non-digit phone
  await assertFails(
    dbFor(BOB).doc(`users/${BOB}`).set(makeProfile(BOB, 'Bob', '+62-812-abc'))
  );

  // Owner updates telemetry
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}`).update({
      latitude: -6.92,
      longitude: 107.62,
      batteryPercent: 75,
      updatedAt: pastDate(500),
    })
  );
});

test('non-friend denied reading another user profile', async () => {
  const aliceDb = dbFor(ALICE);
  const charlieDb = dbFor(CHARLIE);
  await assertSucceeds(aliceDb.doc(`users/${ALICE}`).set(makeProfile(ALICE, 'Alice', ALICE_PHONE)));
  await assertSucceeds(charlieDb.doc(`users/${CHARLIE}`).set(makeProfile(CHARLIE, 'Charlie', CHARLIE_PHONE)));

  await assertFails(charlieDb.doc(`users/${ALICE}`).get());
});

test('friend invite flow by WA phone, accept batch, live read, tamper block, and unfriend', async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const charlieDb = dbFor(CHARLIE);

  // Alice creates profile and sends invite to Bob's phone BEFORE Bob even signs up
  await assertSucceeds(aliceDb.doc(`users/${ALICE}`).set(makeProfile(ALICE, 'Alice', ALICE_PHONE)));
  const inviteId = `${ALICE}_${BOB_PHONE}`;
  await assertSucceeds(
    aliceDb.doc(`friend_invites/${inviteId}`).set({
      fromUid: ALICE,
      fromName: 'Alice',
      fromPhone: ALICE_PHONE,
      fromAvatarEmoji: '👩',
      toPhone: BOB_PHONE,
      status: 'pending',
      createdAt: pastDate(4000),
      updatedAt: pastDate(3000),
    })
  );

  // Later Bob signs up with BOB_PHONE
  await assertSucceeds(bobDb.doc(`users/${BOB}`).set(makeProfile(BOB, 'Bob', BOB_PHONE)));
  await assertSucceeds(charlieDb.doc(`users/${CHARLIE}`).set(makeProfile(CHARLIE, 'Charlie', CHARLIE_PHONE)));

  // Bob queries incoming invites addressed to his phone
  const bobInvitesSnap = await assertSucceeds(
    bobDb.collection('friend_invites').where('toPhone', '==', BOB_PHONE).get()
  );
  assert.equal(bobInvitesSnap.size, 1);

  // Alice queries outgoing invites
  const aliceOutSnap = await assertSucceeds(
    aliceDb.collection('friend_invites').where('fromUid', '==', ALICE).get()
  );
  assert.equal(aliceOutSnap.size, 1);

  // Charlie cannot read or accept Bob's invite
  await assertFails(charlieDb.doc(`friend_invites/${inviteId}`).get());
  await assertFails(
    charlieDb.doc(`friend_invites/${inviteId}`).update({
      status: 'accepted',
      toUid: CHARLIE,
      toName: 'Charlie',
      toAvatarEmoji: '🧑',
      updatedAt: pastDate(1000),
    })
  );

  // Bob accepts invite atomically via WriteBatch updating invite + both users' friendUids
  const batch = bobDb.batch();
  batch.update(bobDb.doc(`friend_invites/${inviteId}`), {
    status: 'accepted',
    toUid: BOB,
    toName: 'Bob',
    toAvatarEmoji: '👨',
    updatedAt: pastDate(1000),
  });
  batch.update(bobDb.doc(`users/${BOB}`), {
    friendUids: [ALICE],
    updatedAt: pastDate(1000),
  });
  batch.update(bobDb.doc(`users/${ALICE}`), {
    friendUids: [BOB],
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(batch.commit());

  // Both friends can now query each other's live position
  const aliceFriends = await assertSucceeds(
    aliceDb.collection('users').where('friendUids', 'array-contains', ALICE).get()
  );
  assert.equal(aliceFriends.size, 1);
  assert.equal(aliceFriends.docs[0].id, BOB);

  const bobFriends = await assertSucceeds(
    bobDb.collection('users').where('friendUids', 'array-contains', BOB).get()
  );
  assert.equal(bobFriends.size, 1);
  assert.equal(bobFriends.docs[0].id, ALICE);

  // Bob cannot tamper with Alice's name or latitude or add Charlie
  await assertFails(
    bobDb.doc(`users/${ALICE}`).update({ name: 'Hacked', updatedAt: pastDate(500) })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE}`).update({ latitude: 0, updatedAt: pastDate(500) })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE}`).update({ friendUids: [BOB, CHARLIE], updatedAt: pastDate(500) })
  );

  // Charlie still cannot read Alice or Bob
  await assertFails(charlieDb.doc(`users/${ALICE}`).get());

  // Bob unfriends Alice atomically
  const unfriendBatch = bobDb.batch();
  unfriendBatch.update(bobDb.doc(`users/${BOB}`), { friendUids: [], updatedAt: pastDate(200) });
  unfriendBatch.update(bobDb.doc(`users/${ALICE}`), { friendUids: [], updatedAt: pastDate(200) });
  await assertSucceeds(unfriendBatch.commit());

  // Now Bob can no longer read Alice
  await assertFails(bobDb.doc(`users/${ALICE}`).get());
});

test('activity feed shared strictly with visibleToUids', async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const charlieDb = dbFor(CHARLIE);

  await assertSucceeds(
    aliceDb.doc('activity_feed/evt_checkin_1').set({
      ownerUid: ALICE,
      ownerName: 'Alice',
      ownerAvatarEmoji: '👩',
      type: 'CHECK_IN',
      title: 'Check-in Aman',
      detail: 'Tiba di rumah',
      latitude: -6.9175,
      longitude: 107.6191,
      resolved: true,
      visibleToUids: [ALICE, BOB],
      createdAt: pastDate(2000),
      updatedAt: pastDate(1000),
    })
  );

  const bobFeed = await assertSucceeds(
    bobDb.collection('activity_feed').where('visibleToUids', 'array-contains', BOB).get()
  );
  assert.equal(bobFeed.size, 1);

  await assertFails(charlieDb.doc('activity_feed/evt_checkin_1').get());
  await assertFails(
    bobDb.doc('activity_feed/evt_checkin_1').update({ resolved: false, updatedAt: pastDate(500) })
  );
});
