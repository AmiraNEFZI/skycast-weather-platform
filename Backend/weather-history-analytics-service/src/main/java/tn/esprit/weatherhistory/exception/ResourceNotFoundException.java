package tn.esprit.weatherhistory.exception;

/**
 * Exception levée quand une ressource demandée n'existe pas (404)
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException observation(Long id) {
        return new ResourceNotFoundException(
                String.format("Observation météo #%d introuvable", id));
    }

    public static ResourceNotFoundException ville(String villeId) {
        return new ResourceNotFoundException(
                String.format("Aucune observation pour la ville '%s'", villeId));
    }

    public static ResourceNotFoundException importLog(Long id) {
        return new ResourceNotFoundException(
                String.format("Journal d'import #%d introuvable", id));
    }
}
