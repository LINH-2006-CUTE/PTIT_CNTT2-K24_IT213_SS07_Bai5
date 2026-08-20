package dto;
import lombok.Builder;
import java.util.List;

@Builder
public record ChatbotResponse(
        String draftEmail,
        List<TicketDto> references
) {}