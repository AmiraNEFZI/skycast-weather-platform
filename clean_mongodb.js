// Script pour nettoyer MongoDB - Supprimer tous les anciens documents
db = db.getSiblingDB('forecast_db');

print("Nettoyage de forecast_db...");

var result1 = db.configurationSynchronisation.deleteMany({});
print("configurationSynchronisation supprimés: " + result1.deletedCount);

var result2 = db.previsionHoraire.deleteMany({});
print("previsionHoraire supprimés: " + result2.deletedCount);

var result3 = db.previsionQuotidienne.deleteMany({});
print("previsionQuotidienne supprimés: " + result3.deletedCount);

var result4 = db.activitePlanifiee.deleteMany({});
print("activitePlanifiee supprimés: " + result4.deletedCount);

print("Nettoyage terminé!");
