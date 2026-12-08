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

test("Unauthenticated user cannot read or write any business data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set({
      userId: ALICE_UID,
      name: "Basmati Rice",
      sku: "RICE-01",
      category: "Groceries",
      purchasePrice: 80.0,
      sellingPrice: 110.0,
      stockQuantity: 25,
      lowStockThreshold: 5,
      unit: "kg",
      sampleData: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("BusinessProfile: owner create/update works, planTier escalation and cross-user reads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Sharma Kirana Store",
      ownerName: "Rajesh Sharma",
      email: "rajesh@example.com",
      language: "en",
      darkMode: true,
      planTier: "FREE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update allowed preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "hi",
      businessName: "Sharma Kirana & Mart",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject client-side subscription plan escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "PRO_MONTHLY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user profile read and top-level user list scraping
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Products & StockMovements: valid Kotlin payloads succeed, @DocumentId id and ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Organic Turmeric 500g",
      sku: "TUR-500",
      category: "Spices",
      purchasePrice: 95.0,
      sellingPrice: 140.0,
      stockQuantity: 40,
      lowStockThreshold: 10,
      unit: "pcs",
      aiDescription: "Pure farm-sourced haldi powder.",
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List products succeeds for owner, fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());

  // Partial stock update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      stockQuantity: 35,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` field inside document body or ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Bad Payload",
      sku: "BAD-1",
      category: "Spices",
      purchasePrice: 10.0,
      sellingPrice: 20.0,
      stockQuantity: 5,
      lowStockThreshold: 2,
      unit: "pcs",
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable stock movement creation succeeds, update fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stock_movements").doc("mov_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Organic Turmeric 500g",
      deltaQuantity: -5,
      previousStock: 40,
      newStock: 35,
      reason: "SALE",
      sampleData: false,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stock_movements").doc("mov_1").update({
      deltaQuantity: 0,
    })
  );
});

test("Customers, Invoices & Terminal Locking: valid flows succeed, tampering & locked updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Mehta Traders",
      phone: "+919876543210",
      totalSpent: 1500.0,
      pendingDue: 500.0,
      orderCount: 1,
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set({
      userId: ALICE_UID,
      invoiceNumber: "DG-2026-0001",
      customerId: "cust_1",
      customerName: "Mehta Traders",
      customerPhone: "+919876543210",
      items: [
        {
          productId: "prod_1",
          productName: "Organic Turmeric 500g",
          quantity: 10,
          unitPrice: 140.0,
          lineTotal: 1400.0,
        },
      ],
      subtotal: 1400.0,
      discountAmount: 0.0,
      gstRatePercent: 5.0,
      gstAmount: 70.0,
      totalAmount: 1470.0,
      paidAmount: 1000.0,
      paymentStatus: "PARTIAL",
      orderStatus: "PROCESSING",
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Transition to COMPLETED + PAID
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({
      orderStatus: "COMPLETED",
      paymentStatus: "PAID",
      paidAmount: 1470.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal lock: COMPLETED + PAID invoice cannot be modified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({
      orderStatus: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Expenses & AI Generations: valid creates succeed and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Shop Electricity Bill",
      category: "Electricity",
      amount: 2450.0,
      expenseDateMillis: Date.now() - 10000,
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future-dated timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_future").set({
      userId: ALICE_UID,
      title: "Future Expense",
      category: "Other",
      amount: 100.0,
      expenseDateMillis: Date.now(),
      sampleData: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_generations").doc("gen_1").set({
      userId: ALICE_UID,
      taskType: "DESCRIPTION",
      promptSummary: "Turmeric powder description",
      language: "hi",
      outputText: "शुद्ध और ताज़ा हल्दी पाउडर आपके किचन के लिए।",
      createdAt: created,
    })
  );
});
