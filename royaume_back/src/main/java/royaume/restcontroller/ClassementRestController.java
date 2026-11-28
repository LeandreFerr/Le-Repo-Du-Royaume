package royaume.restcontroller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import royaume.dto.response.ClassementJoueurResponse;
import royaume.service.ClassementService;

@RestController
@RequestMapping("/api/classement")
public class ClassementRestController {

    private final ClassementService classementService;

    public ClassementRestController(
        ClassementService classementService
    ) {
        this.classementService = classementService;
    }

    @GetMapping
    public ResponseEntity<List<ClassementJoueurResponse>> obtenirClassement() {
        return ResponseEntity.ok(
            classementService.obtenirClassement()
        );
    }

    @GetMapping("/partie/{partieId}")
    public ResponseEntity<List<ClassementJoueurResponse>> obtenirClassementParPartie(
        @PathVariable Integer partieId
    ) {
        return ResponseEntity.ok(
            classementService.obtenirClassementParPartie(partieId)
        );
    }
}