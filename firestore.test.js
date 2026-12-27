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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write profiles, items, or looks", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("items").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("looks").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("items").doc("i1").set({
      userId: ALICE_UID,
      name: "White shirt",
      category: "Top",
      colour: "White",
      tags: ["cotton"],
      sampleItem: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, read, partially update, and delete profile", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = db.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      nickname: "Alice",
      styleNotes: "slim fits",
      avatarStyle: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(profileRef.get());
  await assertSucceeds(
    profileRef.update({
      nickname: "Ali",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject listing users collection
  await assertFails(db.collection("users").get());
  // Reject invalid avatarStyle
  await assertFails(profileRef.update({ avatarStyle: 12, updatedAt: new Date(Date.now() - 500) }));
  // Reject immutable createdAt change
  await assertFails(profileRef.update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) }));
  // Reject ghost field
  await assertFails(profileRef.update({ isAdmin: true, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(profileRef.delete());
});

test("Owner can CRUD wardrobe items and rejects invalid payloads", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const itemsRef = db.collection("users").doc(ALICE_UID).collection("items");

  // List works even when empty
  await assertSucceeds(itemsRef.orderBy("createdAt", "desc").get());

  await assertSucceeds(
    itemsRef.doc("item_1").set({
      userId: ALICE_UID,
      name: "White oxford shirt",
      category: "Top",
      colour: "White",
      tags: ["smart casual", "cotton"],
      sampleItem: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserves immutable fields
  await assertSucceeds(
    itemsRef.doc("item_1").update({
      name: "Crisp white shirt",
      colour: "Off-white",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid category
  await assertFails(
    itemsRef.doc("item_bad").set({
      userId: ALICE_UID,
      name: "Mystery",
      category: "Hat",
      colour: "Black",
      tags: [],
      sampleItem: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    itemsRef.doc("item_id").set({
      id: "item_id",
      userId: ALICE_UID,
      name: "Bad id",
      category: "Top",
      colour: "Blue",
      tags: [],
      sampleItem: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    itemsRef.doc("item_future").set({
      userId: ALICE_UID,
      name: "Future shirt",
      category: "Top",
      colour: "Blue",
      tags: [],
      sampleItem: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(itemsRef.doc("item_1").delete());
});

test("Owner can CRUD saved looks and cross-user access is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const aliceLook = aliceDb.collection("users").doc(ALICE_UID).collection("looks").doc("look_1");
  await assertSucceeds(
    aliceLook.set({
      userId: ALICE_UID,
      title: "Smart Monday Office",
      occasion: "Office",
      weather: "Mild",
      itemIds: ["item_1", "item_2", "item_3"],
      why: "Clean and balanced silhouette. Works effortlessly for office hours.",
      tip: "Roll the cuffs once and tuck cleanly.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceLook.update({
      favorite: true,
      favoritedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceLook.update({
      favorite: false,
      favoritedAt: null,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("looks").orderBy("createdAt", "desc").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("looks").doc("look_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("looks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("items").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(aliceLook.delete());
});

test("config/limits is read-only for signed-in users and denied to unauthenticated", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("config").doc("limits").set({
      styleDaily: 2,
      tagDaily: 3,
      exemptUids: [BOB_UID],
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(unauthDb.collection("config").doc("limits").get());
  await assertSucceeds(aliceDb.collection("config").doc("limits").get());
  await assertFails(aliceDb.collection("config").doc("limits").set({ styleDaily: 999, tagDaily: 999, exemptUids: [] }));
  await assertFails(aliceDb.collection("config").doc("limits").update({ styleDaily: 999 }));
});

test("Per-user daily usage counters enforce monotonic +1 increments, caps, and exempt UIDs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("config").doc("limits").set({
      styleDaily: 2,
      tagDaily: 2,
      exemptUids: [BOB_UID],
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const dayKey = "2026-12-21";
  const aliceUsage = aliceDb.collection("users").doc(ALICE_UID).collection("usage").doc(dayKey);
  const bobUsage = bobDb.collection("users").doc(BOB_UID).collection("usage").doc(dayKey);
  const now = new Date(Date.now() - 2000);

  // Reject cross-user read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("usage").doc(dayKey).get());
  // Reject invalid dayKey
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("usage").doc("bad-date").set({
      style: 1, tag: 0, updatedAt: now,
    })
  );
  // Reject starting at > 1
  await assertFails(aliceUsage.set({ style: 2, tag: 0, updatedAt: now }));
  // Reject bumping both counters at create
  await assertFails(aliceUsage.set({ style: 1, tag: 1, updatedAt: now }));

  // Valid create at 1
  await assertSucceeds(aliceUsage.set({ style: 1, tag: 0, updatedAt: now }));
  // Reject lowering counter
  await assertFails(aliceUsage.update({ style: 0, tag: 0, updatedAt: new Date(Date.now() - 1000) }));
  // Reject skipping +2
  await assertFails(aliceUsage.update({ style: 3, tag: 0, updatedAt: new Date(Date.now() - 1000) }));
  // Reject bumping both counters at once
  await assertFails(aliceUsage.update({ style: 2, tag: 1, updatedAt: new Date(Date.now() - 1000) }));
  // Valid +1 to limit (2)
  await assertSucceeds(aliceUsage.update({ style: 2, tag: 0, updatedAt: new Date(Date.now() - 1000) }));
  // Reject exceeding limit (3 > 2)
  await assertFails(aliceUsage.update({ style: 3, tag: 0, updatedAt: new Date(Date.now() - 500) }));
  // Tag counter can still increment independently
  await assertSucceeds(aliceUsage.update({ style: 2, tag: 1, updatedAt: new Date(Date.now() - 500) }));

  // Exempt UID (Bob) can exceed limit
  await assertSucceeds(bobUsage.set({ style: 1, tag: 0, updatedAt: now }));
  await assertSucceeds(bobUsage.update({ style: 2, tag: 0, updatedAt: new Date(Date.now() - 1500) }));
  await assertSucceeds(bobUsage.update({ style: 3, tag: 0, updatedAt: new Date(Date.now() - 1000) }));

  // QA-05: today's usage doc (written just now) can't be deleted to reset the counter
  await assertFails(aliceUsage.delete());
});

test("Owner can read/write users/{uid}/profile/style with field validation; others denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const aliceStyle = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("style");
  const validPayload = {
    userId: ALICE_UID,
    gender: "Female",
    ageRange: "25–34",
    heightCm: 165,
    heightUnit: "cm",
    bodyType: "Pear",
    bodyTypeSource: "detected",
    faceShape: "Oval",
    faceShapeSource: "chosen",
    preferredFit: "Regular",
    styles: ["Smart casual", "Minimal"],
    lovedColours: ["Navy", "Beige"],
    avoidedColours: ["Orange"],
    purposes: ["Work/office", "Travel"],
    budget: "₹1,000–3,000",
    hairLength: "Medium",
    wantHairstyleSuggestions: true,
    surveyCompleted: true,
    updatedAt: now,
  };

  // Unauthenticated and cross-user denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("style").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("style").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("style").set(validPayload));

  // Wrong document id rejected
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("other").set(validPayload));
  // List rejected
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("profile").get());
  // Invalid gender rejected
  await assertFails(aliceStyle.set({ ...validPayload, gender: "Alien" }));
  // Invalid height rejected
  await assertFails(aliceStyle.set({ ...validPayload, heightCm: 30 }));
  // Invalid fit rejected
  await assertFails(aliceStyle.set({ ...validPayload, preferredFit: "Ultra tight" }));
  // Invalid faceShape / source rejected
  await assertFails(aliceStyle.set({ ...validPayload, faceShape: "Hexagon" }));
  await assertFails(aliceStyle.set({ ...validPayload, bodyTypeSource: "magic" }));
  await assertFails(aliceStyle.set({ ...validPayload, faceShapeSource: "guessed" }));

  // Valid write, read, update (without optional fields), and delete succeed for owner
  await assertSucceeds(aliceStyle.set(validPayload));
  await assertSucceeds(aliceStyle.get());

  const { heightCm, wantHairstyleSuggestions, bodyTypeSource, faceShape, faceShapeSource, ...withoutOptionals } = validPayload;
  await assertSucceeds(aliceStyle.set({ ...withoutOptionals, updatedAt: new Date(Date.now() - 1000) }));
  await assertSucceeds(aliceStyle.delete());
});

