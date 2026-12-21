package tn.esprit.irrigation.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.repository.CultureRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.util.SecurityUtil;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/cultures")
@RequiredArgsConstructor
public class CultureController {

    private final CultureRepository cultureRepository;
    private final ParcelleRepository parcelleRepository;
    private final SecurityUtil securityUtil;

    @GetMapping
    public List<Culture> getAllCultures() {
        return cultureRepository.findAll();
    }

    @GetMapping("/{id}")
    public Culture getById(@PathVariable Long id) {
        return cultureRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Culture introuvable"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Culture creer(@Valid @RequestBody Culture culture) {
        securityUtil.requireAdmin();
        
        // Vérifier que le nom n'est pas déjà pris
        if (cultureRepository.existsByNom(culture.getNom())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, 
                    "Une culture avec ce nom existe déjà : " + culture.getNom());
        }

        return cultureRepository.save(culture);
    }

    @PutMapping("/{id}")
    public Culture modifier(@PathVariable Long id, @Valid @RequestBody Culture culture) {
        securityUtil.requireAdmin();
        
        Culture existante = cultureRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Culture introuvable"));

        // Vérifier unicité du nom (si changé)
        if (!existante.getNom().equals(culture.getNom()) && cultureRepository.existsByNom(culture.getNom())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, 
                    "Une culture avec ce nom existe déjà : " + culture.getNom());
        }

        culture.setId(id);
        return cultureRepository.save(culture);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        securityUtil.requireAdmin();
        
        Culture culture = cultureRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Culture introuvable"));

        // Vérifier qu'aucune parcelle ne l'utilise
        long nbParcelles = parcelleRepository.countByCultureId(id);
        if (nbParcelles > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, 
                    "Culture utilisée par " + nbParcelles + " parcelle(s)");
        }

        cultureRepository.delete(culture);
    }
}

