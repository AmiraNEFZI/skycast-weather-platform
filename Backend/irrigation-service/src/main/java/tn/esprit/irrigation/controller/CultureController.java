package tn.esprit.irrigation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.repository.CultureRepository;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/cultures")
@RequiredArgsConstructor
public class CultureController {

    private final CultureRepository cultureRepository;

    @GetMapping
    public List<Culture> getAllCultures() {
        return cultureRepository.findAll();
    }
}
