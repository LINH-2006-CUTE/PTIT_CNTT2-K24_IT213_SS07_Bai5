package dto;

import lombok.Builder;

@Builder
public record TicketDto(
        String ticketId,
        String complaintContent,
        String resolution,
        Double similarityScore
) {}