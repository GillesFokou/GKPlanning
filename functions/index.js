
const {setGlobalOptions} = require("firebase-functions");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");

initializeApp();

const db = getFirestore();

setGlobalOptions({maxInstances: 10});


// INSCRIPTION D'UN BENEVOLE A UNE MISSION
exports.participerMission = onCall(async (request) => {

    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Tu dois être connecté.");
    }

    const userId = request.auth.uid;
    const missionId = request.data.missionId;
    const benevoleName = request.data.benevoleName;

    if (typeof missionId !== "string" || !missionId.trim() ||
        typeof benevoleName !== "string" || !benevoleName.trim()) {
        throw new HttpsError("invalid-argument", "Informations manquantes.");
    }

    const userRef = db.collection("users").doc(userId);
    const missionRef = db.collection("missions").doc(missionId);
    const participationRef = missionRef.collection("participations").doc(userId);

    return db.runTransaction(async (transaction) => {

        const userDoc = await transaction.get(userRef);
        const missionDoc = await transaction.get(missionRef);
        const participationDoc = await transaction.get(participationRef);

        if (!userDoc.exists || userDoc.data().role !== "benevole") {
            throw new HttpsError("permission-denied", "Seul un bénévole peut participer.");
        }

        if (!missionDoc.exists) {
            throw new HttpsError("not-found", "Cette mission n'existe plus.");
        }

        if (participationDoc.exists) {
            throw new HttpsError("already-exists", "Tu participes déjà à cette mission.");
        }

        const mission = missionDoc.data();

        if (mission.status !== "PENDING") {
            throw new HttpsError("failed-precondition", "Cette mission n'est plus disponible.");
        }

        if (typeof mission.expirationAt !== "number" ||
            mission.expirationAt <= Date.now()) {
            throw new HttpsError("failed-precondition", "Cette mission a expiré.");
        }

        const maxVolunteers = mission.maxVolunteers || 0;
        const volunteersCount = mission.volunteersCount || 0;

        if (maxVolunteers <= 0 || volunteersCount >= maxVolunteers) {
            throw new HttpsError("resource-exhausted", "Il n'y a plus de place disponible.");
        }

        transaction.set(participationRef, {
            userId: userId,
            benevoleName: benevoleName.trim(),
            joinedAt: Date.now()
        });

        transaction.update(missionRef, {
            volunteersCount: volunteersCount + 1
        });

        return {success: true};
    });
});


// ANNULATION DE LA PARTICIPATION D'UN BENEVOLE
exports.annulerParticipation = onCall(async (request) => {

    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Tu dois être connecté.");
    }

    const userId = request.auth.uid;
    const missionId = request.data.missionId;

    if (typeof missionId !== "string" || !missionId.trim()) {
        throw new HttpsError("invalid-argument", "Identifiant de mission manquant.");
    }

    const userRef = db.collection("users").doc(userId);
    const missionRef = db.collection("missions").doc(missionId);
    const participationRef = missionRef.collection("participations").doc(userId);

    return db.runTransaction(async (transaction) => {

        const userDoc = await transaction.get(userRef);
        const missionDoc = await transaction.get(missionRef);
        const participationDoc = await transaction.get(participationRef);

        if (!userDoc.exists || userDoc.data().role !== "benevole") {
            throw new HttpsError("permission-denied", "Seul un bénévole peut annuler sa participation.");
        }

        if (!missionDoc.exists) {
            throw new HttpsError("not-found", "Cette mission n'existe plus.");
        }

        if (!participationDoc.exists) {
            throw new HttpsError("not-found", "Tu ne participes pas à cette mission.");
        }

        const volunteersCount = missionDoc.data().volunteersCount || 0;

        transaction.delete(participationRef);

        transaction.update(missionRef, {
            volunteersCount: Math.max(0, volunteersCount - 1)
        });

        return {success: true};
    });
});