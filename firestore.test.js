const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nexora_123";
const BOB_UID = "bob_nexora_456";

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

const pastDate = (msOffset = 2000) => new Date(Date.now() - msOffset);

test("Unauthenticated user cannot read or write any Nexora collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Hack",
      prompt: "Hack",
      category: "RESEARCH",
      assignedAgentId: "ceo",
      assignedAgentName: "CEO Orchestrator",
      modelUsed: "gemini-3.8-flash",
      status: "QUEUED",
      planSteps: ["Step 1"],
      resultContent: "",
      requiresApproval: false,
      tokensEstimated: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create, partial update, shadow field & future timestamp rejection, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      dailyTokenLimit: 100000,
      monthlyBudgetUsd: 25.0,
      tokensUsedToday: 0,
      totalRequests: 0,
      imagesGenerated: 0,
      emergencyStop: false,
      preferredModel: "gemini-3.8-flash",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      tokensUsedToday: 1200,
      totalRequests: 1,
      emergencyStop: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(200),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject cross-user read & write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      emergencyStop: false,
      updatedAt: pastDate(100),
    })
  );
});

test("Projects & Tasks: owner CRUD, list, terminal CANCELLED lock, and @DocumentId id rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Create Project (no 'id' field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Launch Campaign",
      department: "Marketing",
      summary: "Multi-channel launch plan",
      agentName: "Marketing Strategist",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra 'id' key matching @DocumentId trap guard
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad").set({
      id: "proj_bad",
      userId: ALICE_UID,
      title: "Bad Project",
      department: "Marketing",
      summary: "Should fail",
      agentName: "CEO",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own projects succeeds; Bob cannot list Alice's projects
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create Task
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Market Research",
      prompt: "Analyze EV trends in 2026",
      category: "Research",
      assignedAgentId: "deep_research",
      assignedAgentName: "Deep Research Expert",
      modelUsed: "gemini-3.8-flash",
      status: "RUNNING",
      planSteps: ["Scan domain", "Synthesize report"],
      resultContent: "",
      requiresApproval: false,
      tokensEstimated: 450,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cancel task -> terminal state
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );

  // Subsequent update on CANCELLED task must be rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "RUNNING",
      updatedAt: pastDate(200),
    })
  );
});

test("Conversations, Messages (Parent Gate), Workflows, Knowledge, and Providers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Orphaned message without parent conversation must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_missing")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "user",
        agentName: "CEO Orchestrator",
        content: "Hello",
        modelUsed: "gemini-3.8-flash",
        createdAt: created,
      })
  );

  // Create conversation then message succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "App Architecture",
      agentId: "ceo",
      agentName: "CEO Orchestrator",
      lastMessage: "Hello",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "user",
        agentName: "CEO Orchestrator",
        content: "Design a multi-agent workflow",
        modelUsed: "gemini-3.8-flash",
        createdAt: created,
      })
  );

  // Workflow CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_1").set({
      userId: ALICE_UID,
      name: "Daily Briefing",
      description: "Summarize priorities every morning",
      triggerType: "SCHEDULE",
      steps: ["Read Knowledge", "Generate Plan", "Notify"],
      status: "IDLE",
      runCount: 0,
      lastRunLog: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Knowledge CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("knowledge").doc("kn_1").set({
      userId: ALICE_UID,
      title: "Brand Voice",
      category: "Brand",
      content: "Futuristic, crisp, technical yet approachable.",
      tags: ["brand", "voice"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Provider Config CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("providers").doc("prov_openai").set({
      userId: ALICE_UID,
      name: "OpenAI",
      category: "LLM",
      endpointUrl: "https://api.openai.com/v1/models",
      selectedModel: "gpt-4o",
      status: "DISCONNECTED",
      lastCheckedNote: "Not configured yet",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("knowledge").doc("kn_future").set({
      userId: ALICE_UID,
      title: "Future Tamper",
      category: "Brand",
      content: "Test",
      tags: [],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Bob cannot read Alice's knowledge or workflows
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("knowledge").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("workflows").get()
  );
});
