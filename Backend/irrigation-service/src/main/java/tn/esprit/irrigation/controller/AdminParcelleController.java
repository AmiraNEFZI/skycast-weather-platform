package tn.esprit.irrigation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.AdminParcelleResponse;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.service.AdminParcelleService;

import java.util.List;

/**
 * Controller admin pour consultation des parcelles de tous les utilisateurs.
 * Lecture seule : pas de modification/suppression (propriété de l'agriculteur).
 */
@RestController
@RequestMapping("/api/irrigation/admin/parcelles")
@RequiredArgsConstructor
public class AdminParcelleController {

    private final AdminParcelleService adminParcelleService;

    /**
     * Liste toutes les parcelles avec filtres optionnels.
     *
     * @param villeId filtre par ville (optionnel)
     * @param statut  filtre par statut ACTIVE/TERMINEE (optionnel)
     * @return liste des parcelles enrichies avec userId
     */
    @GetMapping
    public List<AdminParcelleResponse> listerParcelles(
            @RequestParam(required = false) String villeId,
            @RequestParam(required = false) StatutParcelle statut) {
        return adminParcelleService.listerParcelles(villeId, statut);
    }
}
