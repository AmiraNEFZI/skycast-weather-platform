package tn.esprit.irrigation.controller;

import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.event.IrrigationEventPublisher;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/irrigation/admin/event-test")
public class EventTestController {
    
    private final IrrigationEventPublisher publisher;

    public EventTestController(IrrigationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @PostMapping("/reserve-low")
    public String testReserveBasse() {
        publisher.publierReserveBasse(
                "demo-user", 
                12L, 
                "Parcelle Nord", 
                16.2, 
                21.0, 
                38, 
                LocalDate.now()
        );
        return "envoyé";
    }

    @PostMapping("/restriction")
    public String testRestriction() {
        publisher.publierRestriction(
                5L, 
                "sfax",
                "Sfax",  // villeNom ajouté
                LocalDate.now(), 
                LocalDate.now().plusDays(30), 
                "Sécheresse \"sévère\"", 
                List.of("demo-user", "u-77")
        );
        return "envoyé";
    }

    @PostMapping("/bilan")
    public String testBilan() {
        publisher.publierBilan(
                12L, 
                "demo-user", 
                "tunis",
                "Tunis",  // villeNom ajouté
                "Tomate", 
                LocalDate.now().minusDays(1), 
                1.4, 
                0.0, 
                1.6, 
                0.0, 
                16.2, 
                38
        );
        return "envoyé";
    }
}
