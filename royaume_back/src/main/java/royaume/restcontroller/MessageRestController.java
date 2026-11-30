
package royaume.restcontroller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import royaume.dto.request.MessageRequest;
import royaume.dto.response.MessageResponse;
import royaume.service.AutorisationService;
import royaume.service.MessageService;

@RestController
@RequestMapping("/api/messages")
public class MessageRestController {

    private final MessageService messageService;
    private final AutorisationService autorisationService;

    public MessageRestController(
            MessageService messageService,
            AutorisationService autorisationService) {
        this.messageService = messageService;
        this.autorisationService = autorisationService;
    }

    @GetMapping("/recus/{destinataireId}")
public ResponseEntity<?> getMessagesRecus(
        @PathVariable Integer destinataireId,
        Authentication authentication) {

    autorisationService.verifierProprietaireDestinataireMessage(destinataireId, authentication);

    return ResponseEntity.ok(
        messageService.getMessagesRecus(destinataireId)
    );
}


    @PostMapping("/envoyer")
    public ResponseEntity<?> envoyerMessage(
            @RequestBody MessageRequest request,
            Authentication authentication) {

        autorisationService.verifierProprietaireUtilisateur(request.expediteurId(), authentication);

        try {
            MessageResponse response =
                    messageService.envoyerMessage(request);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {

            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    @PatchMapping("/{messageId}/lu")
public ResponseEntity<?> marquerCommeLu(
        @PathVariable Integer messageId,
        Authentication authentication) {

    autorisationService.verifierProprietaireUtilisateur(
        messageService.trouverDestinataireIdParMessage(messageId),
        authentication
    );

    messageService.marquerCommeLu(messageId);
    return ResponseEntity.noContent().build();
}
}
