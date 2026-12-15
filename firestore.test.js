const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "customer_123";
const OTHER_CUSTOMER_UID = "customer_999";
const DRIVER_UID = "driver_456";
const UNAPPROVED_DRIVER_UID = "driver_unapproved_789";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "gstsunilkusm2580@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validCustomerPayload(uid = CUSTOMER_UID) {
  const now = pastTime();
  return {
    userId: uid,
    fullName: "Sita Tharu",
    email: "sita@example.com",
    phone: "+9779848001122",
    phoneVerified: true,
    wardNumber: 6,
    address: "Jayanagar, Barabardiya-6",
    language: "en",
    rating: 5.0,
    totalRides: 0,
    accountStatus: "ACTIVE",
    pinConfigured: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validDriverPayload(uid = DRIVER_UID) {
  const now = pastTime();
  return {
    userId: uid,
    fullName: "Ram Bahadur Tharu",
    email: "ram@example.com",
    phone: "+9779858002233",
    phoneVerified: true,
    vehicleType: "BIKE",
    vehicleModel: "Bajaj Pulsar 150",
    vehicleNumber: "Bhe 5 Pa 2418",
    licenseNumber: "06-02-884412",
    citizenshipNumber: "65-01-74-01928",
    wardNumber: 4,
    address: "Magaragadi, Barabardiya-4",
    approvalStatus: "PENDING",
    online: false,
    currentLat: 28.3185,
    currentLng: 81.4280,
    insideMunicipality: true,
    rating: 5.0,
    totalRides: 0,
    totalEarningsNpr: 0.0,
    commissionDueNpr: 0.0,
    createdAt: now,
    updatedAt: now,
  };
}

function validRidePayload(customerId = CUSTOMER_UID, overrides = {}) {
  const now = pastTime();
  return {
    rideCode: "BP-2026-1001",
    customerId,
    customerName: "Sita Tharu",
    customerPhone: "+9779848001122",
    vehicleType: "BIKE",
    pickupAddress: "Jayanagar Chowk, Barabardiya-6",
    pickupLat: 28.3185,
    pickupLng: 81.4280,
    dropoffAddress: "Magaragadi Bazaar, Barabardiya-4",
    dropoffLat: 28.2950,
    dropoffLng: 81.4020,
    distanceKm: 3.6,
    estimatedMinutes: 9,
    offeredFareNpr: 120.0,
    finalFareNpr: 120.0,
    commissionNpr: 12.0,
    driverNetNpr: 108.0,
    paymentMethod: "CASH",
    paymentStatus: "PENDING",
    status: "REQUESTED",
    shareCustomerLiveLocation: true,
    customerLat: 28.3185,
    customerLng: 81.4280,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  await assertFails(unauthDb.collection("customers").doc(CUSTOMER_UID).get());
  await assertFails(unauthDb.collection("rides").get());
  await assertFails(unauthDb.collection("driver_presence").get());
  await assertFails(
    unauthDb.collection("customers").doc(CUSTOMER_UID).set(validCustomerPayload())
  );
});

test("Customer profile isolation, partial updates, and ghost-field rejection", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();

  await assertSucceeds(
    custDb.collection("customers").doc(CUSTOMER_UID).set(validCustomerPayload())
  );

  // Partial update succeeds
  await assertSucceeds(
    custDb.collection("customers").doc(CUSTOMER_UID).update({
      language: "ne",
      wardNumber: 7,
      updatedAt: pastTime(1000),
    })
  );

  // Ghost field or status escalation fails
  await assertFails(
    custDb.collection("customers").doc(CUSTOMER_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    custDb.collection("customers").doc(CUSTOMER_UID).update({
      isAdmin: true,
      updatedAt: pastTime(1000),
    })
  );

  // Other customer cannot read PII or write
  await assertFails(otherDb.collection("customers").doc(CUSTOMER_UID).get());
  await assertFails(
    otherDb.collection("customers").doc(CUSTOMER_UID).update({
      fullName: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );

  // Scoped list query succeeds; unfiltered query fails
  await assertSucceeds(
    custDb.collection("customers").where("userId", "==", CUSTOMER_UID).get()
  );
  await assertFails(custDb.collection("customers").get());
});

test("Driver registration enforces PENDING & prevents self-approval; PII stays isolated", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).set(validDriverPayload())
  );

  // Driver cannot self-approve
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      approvalStatus: "APPROVED",
      updatedAt: pastTime(1000),
    })
  );

  // Driver cannot create approved presence
  await assertFails(
    driverDb.collection("driver_presence").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      displayName: "Ram Bahadur Tharu",
      vehicleType: "BIKE",
      vehicleModel: "Bajaj Pulsar 150",
      vehicleNumber: "Bhe 5 Pa 2418",
      rating: 5.0,
      totalRides: 0,
      approved: true,
      online: true,
      insideMunicipality: true,
      lat: 28.3185,
      lng: 81.4280,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unapproved presence creation succeeds with approved: false
  await assertSucceeds(
    driverDb.collection("driver_presence").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      displayName: "Ram Bahadur Tharu",
      vehicleType: "BIKE",
      vehicleModel: "Bajaj Pulsar 150",
      vehicleNumber: "Bhe 5 Pa 2418",
      rating: 5.0,
      totalRides: 0,
      approved: false,
      online: false,
      insideMunicipality: true,
      lat: 28.3185,
      lng: 81.4280,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot read private /drivers/{driverId} PII
  await assertFails(custDb.collection("drivers").doc(DRIVER_UID).get());
});

test("Municipality geofence in rules accepts Barabardiya rides and rejects Kathmandu/Gulariya rides", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  // Valid Barabardiya Municipality ride
  await assertSucceeds(
    custDb.collection("rides").doc("ride_valid").set(validRidePayload())
  );

  // Reject Kathmandu pickup (27.7172, 85.3240)
  await assertFails(
    custDb.collection("rides").doc("ride_ktm").set(
      validRidePayload(CUSTOMER_UID, {
        pickupAddress: "Kathmandu",
        pickupLat: 27.7172,
        pickupLng: 85.3240,
      })
    )
  );

  // Reject Gulariya dropoff outside municipality (28.2058, 81.3450)
  await assertFails(
    custDb.collection("rides").doc("ride_gulariya").set(
      validRidePayload(CUSTOMER_UID, {
        dropoffAddress: "Gulariya",
        dropoffLat: 28.2058,
        dropoffLng: 81.3450,
      })
    )
  );
});

test("Ride booking lifecycle: approved driver vs unapproved driver & terminal locking", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("driver_presence").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      displayName: "Ram Bahadur Tharu",
      vehicleType: "BIKE",
      vehicleModel: "Bajaj Pulsar 150",
      vehicleNumber: "Bhe 5 Pa 2418",
      rating: 4.9,
      totalRides: 12,
      approved: true,
      online: true,
      insideMunicipality: true,
      lat: 28.3160,
      lng: 81.4250,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("driver_presence").doc(UNAPPROVED_DRIVER_UID).set({
      userId: UNAPPROVED_DRIVER_UID,
      displayName: "Unapproved Driver",
      vehicleType: "BIKE",
      vehicleModel: "Hero Splendor",
      vehicleNumber: "Bhe 1 Pa 1111",
      rating: 5.0,
      totalRides: 0,
      approved: false,
      online: true,
      insideMunicipality: true,
      lat: 28.3170,
      lng: 81.4260,
      createdAt: now,
      updatedAt: now,
    });
  });

  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const unapprovedDb = testEnv.authenticatedContext(UNAPPROVED_DRIVER_UID).firestore();

  // Customer queries approved online in-municipality drivers
  await assertSucceeds(
    custDb
      .collection("driver_presence")
      .where("approved", "==", true)
      .where("online", "==", true)
      .where("insideMunicipality", "==", true)
      .get()
  );

  // Customer creates ride request
  await assertSucceeds(
    custDb.collection("rides").doc("ride_1").set(validRidePayload())
  );

  // Unapproved driver CANNOT accept or counter-offer
  await assertFails(
    unapprovedDb.collection("rides").doc("ride_1").update({
      driverId: UNAPPROVED_DRIVER_UID,
      driverName: "Unapproved Driver",
      driverPhone: "+9779800000000",
      vehicleNumber: "Bhe 1 Pa 1111",
      finalFareNpr: 120.0,
      commissionNpr: 12.0,
      driverNetNpr: 108.0,
      status: "ACCEPTED",
      driverLat: 28.3170,
      driverLng: 81.4260,
      updatedAt: pastTime(1000),
    })
  );

  // Approved driver proposes counter-fare
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      driverId: DRIVER_UID,
      driverName: "Ram Bahadur Tharu",
      driverPhone: "+9779858002233",
      vehicleNumber: "Bhe 5 Pa 2418",
      counterFareNpr: 140.0,
      status: "COUNTER_OFFERED",
      driverLat: 28.3160,
      driverLng: 81.4250,
      updatedAt: pastTime(1000),
    })
  );

  // Customer accepts counter-fare
  await assertSucceeds(
    custDb.collection("rides").doc("ride_1").update({
      finalFareNpr: 140.0,
      commissionNpr: 14.0,
      driverNetNpr: 126.0,
      status: "ACCEPTED",
      updatedAt: pastTime(900),
    })
  );

  // Driver starts and completes ride
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "IN_PROGRESS",
      driverLat: 28.3100,
      driverLng: 81.4180,
      updatedAt: pastTime(800),
    })
  );
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      paymentStatus: "PAID",
      driverLat: 28.2950,
      driverLng: 81.4020,
      updatedAt: pastTime(700),
    })
  );

  // Terminal state lock: cannot revert COMPLETED to REQUESTED
  await assertFails(
    driverDb.collection("rides").doc("ride_1").update({
      status: "REQUESTED",
      updatedAt: pastTime(500),
    })
  );
});

test("Admin RBAC: verified admin succeeds; spoofed unverified email and ordinary user fail", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const now = pastTime();

  const settingsPayload = {
    companyName: "BARBARDIYA PATHAO",
    bikeBaseFareNpr: 35.0,
    bikePerKmNpr: 18.0,
    autoBaseFareNpr: 50.0,
    autoPerKmNpr: 28.0,
    commissionPercent: 10.0,
    cashEnabled: true,
    esewaEnabled: true,
    khaltiEnabled: true,
    serviceActive: true,
    boundaryName: "Barabardiya Municipality, Bardiya",
    minLat: 28.220,
    maxLat: 28.440,
    minLng: 81.330,
    maxLng: 81.530,
    updatedBy: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Spoofed unverified email and customer cannot write company settings
  await assertFails(
    spoofDb.collection("company_settings").doc("config").set(settingsPayload)
  );
  await assertFails(
    custDb.collection("company_settings").doc("config").set(settingsPayload)
  );

  // Verified admin succeeds
  await assertSucceeds(
    adminDb.collection("company_settings").doc("config").set(settingsPayload)
  );
});

test("Multi-driver offers, ride chat, wallet anti-tampering, and saved place geofencing", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("driver_presence").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      displayName: "Ram Bahadur Tharu",
      vehicleType: "BIKE",
      vehicleModel: "Bajaj Pulsar 150",
      vehicleNumber: "Bhe 5 Pa 2418",
      rating: 4.9,
      totalRides: 12,
      approved: true,
      online: true,
      insideMunicipality: true,
      lat: 28.3160,
      lng: 81.4250,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("wallets").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      role: "CUSTOMER",
      balanceNpr: 500.0,
      refundBalanceNpr: 0.0,
      promoCreditsNpr: 50.0,
      totalEarnedNpr: 0.0,
      totalCommissionNpr: 0.0,
      cashCollectedNpr: 0.0,
      digitalEarningsNpr: 0.0,
      createdAt: now,
      updatedAt: now,
    });
  });

  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();

  // Create ride
  await assertSucceeds(
    custDb.collection("rides").doc("ride_offers_1").set(validRidePayload())
  );

  // Approved driver submits fare offer
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_offers_1").collection("offers").doc(DRIVER_UID).set({
      rideId: "ride_offers_1",
      driverId: DRIVER_UID,
      driverName: "Ram Bahadur Tharu",
      driverPhone: "+9779858002233",
      vehicleType: "BIKE",
      vehicleModel: "Bajaj Pulsar 150",
      vehicleNumber: "Bhe 5 Pa 2418",
      driverRating: 4.9,
      distanceToPickupKm: 1.2,
      etaMinutes: 4,
      proposedFareNpr: 135.0,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer accepts driver offer
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_offers_1").collection("offers").doc(DRIVER_UID).get()
  );
  await assertSucceeds(
    custDb.collection("rides").doc("ride_offers_1").collection("offers").doc(DRIVER_UID).update({
      status: "ACCEPTED",
      updatedAt: pastTime(500),
    })
  );

  // Ride chat works for customer, fails for unrelated user
  await assertSucceeds(
    custDb.collection("rides").doc("ride_offers_1").collection("messages").doc("msg1").set({
      rideId: "ride_offers_1",
      senderId: CUSTOMER_UID,
      senderRole: "CUSTOMER",
      senderName: "Sita Tharu",
      text: "Please wait near Jayanagar chowk",
      createdAt: now,
    })
  );
  await assertFails(
    otherDb.collection("rides").doc("ride_offers_1").collection("messages").doc("msg2").set({
      rideId: "ride_offers_1",
      senderId: OTHER_CUSTOMER_UID,
      senderRole: "CUSTOMER",
      senderName: "Stranger",
      text: "Unauthorized chat",
      createdAt: now,
    })
  );

  // Customer CANNOT inflate wallet balance directly
  await assertFails(
    custDb.collection("wallets").doc(CUSTOMER_UID).update({
      balanceNpr: 9999.0,
      updatedAt: pastTime(200),
    })
  );
  // Customer CAN spend from wallet balance
  await assertSucceeds(
    custDb.collection("wallets").doc(CUSTOMER_UID).update({
      balanceNpr: 380.0,
      updatedAt: pastTime(200),
    })
  );

  // Saved place inside Barabardiya succeeds; outside Barabardiya fails
  await assertSucceeds(
    custDb.collection("saved_places").doc("home_1").set({
      userId: CUSTOMER_UID,
      label: "My Home",
      category: "HOME",
      address: "Jayanagar-6, Barabardiya",
      lat: 28.3185,
      lng: 81.4280,
      createdAt: now,
    })
  );
  await assertFails(
    custDb.collection("saved_places").doc("ktm_home").set({
      userId: CUSTOMER_UID,
      label: "Kathmandu",
      category: "WORK",
      address: "Kathmandu",
      lat: 27.7172,
      lng: 85.3240,
      createdAt: now,
    })
  );
});

