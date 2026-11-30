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

test("Unauthenticated user: cannot read or write tasks or habits", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("habits").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .set({
        userId: ALICE_UID,
        title: "Unauthorized task",
        dateKey: "2026-11-29",
        startMinute: 540,
        durationMinutes: 30,
        category: "WORK",
        priority: "HIGH",
        completed: false,
        reminderMinutesBefore: 15,
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Authenticated owner: valid Kotlin create, toggle, edit, and query for tasks succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Create without optional notes (omitted via filterValues) and without @DocumentId `id`
  await assertSucceeds(
    tasksRef.doc("task_1").set({
      userId: ALICE_UID,
      title: "Morning architecture review",
      dateKey: "2026-11-29",
      startMinute: 540,
      durationMinutes: 45,
      category: "WORK",
      priority: "HIGH",
      completed: false,
      reminderMinutesBefore: 15,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List query matching Kotlin repository observeTasks(userId)
  await assertSucceeds(tasksRef.get());

  // Toggle completion partial update
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Full task edit partial update preserving createdAt & userId
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      title: "Updated review",
      notes: "Bring Q4 roadmap",
      priority: "MEDIUM",
      category: "PERSONAL",
      reminderMinutesBefore: 30,
      tags: ["roadmap", "focus"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject oversized tags list (> 10)
  await assertFails(
    tasksRef.doc("task_1").update({
      tags: ["t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "t11"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete task
  await assertSucceeds(tasksRef.doc("task_1").delete());
});

test("Tasks security: rejects ghost fields, invalid category/priority, future timestamps, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_bad_id")
      .set({
        id: "task_bad_id",
        userId: ALICE_UID,
        title: "Invalid with id field",
        dateKey: "2026-11-29",
        startMinute: 600,
        durationMinutes: 30,
        category: "WORK",
        priority: "HIGH",
        completed: false,
        reminderMinutesBefore: 10,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid category enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_bad_cat")
      .set({
        userId: ALICE_UID,
        title: "Invalid category",
        dateKey: "2026-11-29",
        startMinute: 600,
        durationMinutes: 30,
        category: "INVALID_CAT",
        priority: "HIGH",
        completed: false,
        reminderMinutesBefore: 10,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_future")
      .set({
        userId: ALICE_UID,
        title: "Future timestamp",
        dateKey: "2026-11-29",
        startMinute: 600,
        durationMinutes: 30,
        category: "WORK",
        priority: "LOW",
        completed: false,
        reminderMinutesBefore: -1,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Valid seed for Alice, then verify Bob cannot read, update, or delete
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("alice_task")
      .set({
        userId: ALICE_UID,
        title: "Alice private task",
        dateKey: "2026-11-29",
        startMinute: 480,
        durationMinutes: 30,
        category: "HEALTH",
        priority: "MEDIUM",
        completed: false,
        reminderMinutesBefore: 5,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("alice_task").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("alice_task").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("alice_task").delete());

  // Reject immutable createdAt mutation by owner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("alice_task").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid Kotlin habit create, check-off, edit, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const habitsRef = aliceDb.collection("users").doc(ALICE_UID).collection("habits");

  await assertSucceeds(
    habitsRef.doc("habit_1").set({
      userId: ALICE_UID,
      title: "15m Morning Mobility",
      category: "HEALTH",
      preferredTime: "MORNING",
      completedDates: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(habitsRef.get());

  // Check off today
  await assertSucceeds(
    habitsRef.doc("habit_1").update({
      completedDates: ["2026-11-28", "2026-11-29"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit habit details
  await assertSucceeds(
    habitsRef.doc("habit_1").update({
      title: "20m Morning Mobility",
      category: "HEALTH",
      preferredTime: "MORNING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user habit access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("habits").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_1").delete());

  // Owner can delete
  await assertSucceeds(habitsRef.doc("habit_1").delete());
});
