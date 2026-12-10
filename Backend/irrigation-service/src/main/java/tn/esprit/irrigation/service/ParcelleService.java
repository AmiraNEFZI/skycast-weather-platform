package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.ParcelleRequest;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.repository.CultureRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ParcelleService {

    private final ParcelleRepository parcelleRepository;
    private final CultureRepository cultureRepository;

    @Transactional
    public int terminerParVille(String villeId) {
        List<Parcelle> liste = parcelleRepository.findByVilleIdAndStatut(villeId, StatutParcelle.ACTIVE);
        liste.forEach(p -> p.setStatut(StatutParcelle.TERMINEE));
        return liste.size();
    }

    @Transactional
    public Parcelle creer(String userId, ParcelleRequest req) {
        Culture culture = cultureRepository.findById(req.getCultureId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Culture introuvable : id=" + req.getCultureId()
                ));

        Parcelle parcelle = new Parcelle();
        parcelle.setUserId(userId);
        parcelle.setVilleId(req.getVilleId());
        parcelle.setLatitude(req.getLatitude());
        parcelle.setLongitude(req.getLongitude());
        parcelle.setNom(req.getNom());
        parcelle.setSurfaceHa(req.getSurfaceHa());
        parcelle.setDateSemis(req.getDateSemis());
        parcelle.setTypeSol(req.getTypeSol());
        parcelle.setModeIrrigation(req.getModeIrrigation());
        parcelle.setDebitPompeM3h(req.getDebitPompeM3h());
        parcelle.setCulture(culture);
        parcelle.setStatut(StatutParcelle.ACTIVE);
        // reserveUtileMm reste null (aucune logique existante)

        return parcelleRepository.save(parcelle);
    }

    public List<Parcelle> listerParUtilisateur(String userId) {
        return parcelleRepository.findByUserId(userId);
    }
}
