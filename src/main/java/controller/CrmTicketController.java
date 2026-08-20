package controller;

import dto.ChatbotResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import service.TicketRagService;

@RestController
@RequestMapping("/api/v1/crm/tickets")
@RequiredArgsConstructor
public class CrmTicketController {

    private final TicketRagService ticketRagService;

    @PostMapping("/draft-response")
    public ResponseEntity<ChatbotResponse> generateDraftEmail(@RequestParam("complaint") String complaint) {
        ChatbotResponse response = ticketRagService.generateDraftResponse(complaint);
        return ResponseEntity.ok(response);
    }
}