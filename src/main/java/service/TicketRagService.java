package service;

import com.openai.models.vectorstores.VectorStore;
import dto.ChatbotResponse;
import dto.TicketDto;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TicketRagService {

    private final ChatClient chatClient;
    private final PgVectorStore vectorStore;

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            Bạn là chuyên gia Chăm sóc Khách hàng (CSKH) chuyên nghiệp của hệ thống bán lẻ Rikkei Retail.
            Nhiệm vụ của bạn là dựa vào THÔNG TIN CÁC TICKET TƯƠNG ĐỒNG ĐÃ XỬ LÝ dưới đây để soạn thảo một email phản hồi gợi ý (Draft Response) lịch sự, chuẩn mực và chính xác gửi tới khách hàng.

            CÁC NGUYÊN TẮC:
            1. Chỉ sử dụng thông tin và cách giải quyết có trong phần NGỮ CẢNH TICKET TƯƠNG TỰ.
            2. Không tự ý bịa đặt cam kết, chính sách bảo hành hoặc bồi thường nằm ngoài ngữ cảnh.
            3. Văn phong trang trọng, đồng cảm và tôn trọng khách hàng.

            NGỮ CẢNH TICKET TƯƠNG TỰ:
            ${context}
            """;

    @Transactional(readOnly = true)
    public ChatbotResponse generateDraftResponse(String newComplaint) {
        SearchRequest searchRequest = SearchRequest.builder()
                .query(newComplaint)
                .topK(3)
                .similarityThreshold(0.6)
                .build();

        List<Document> matchedDocuments = vectorStore.similaritySearch(searchRequest);

        if (matchedDocuments == null || matchedDocuments.isEmpty()) {
            return ChatbotResponse.builder()
                    .draftEmail("Kính gửi Quý khách,\n\nRikkei Retail đã tiếp nhận phản hồi khiếu nại của Quý khách. Do trường hợp này cần kiểm tra kỹ thuật chi tiết hơn, hệ thống đã chuyển tiếp thông tin tới chuyên viên cao cấp phụ trách để giải quyết. Chúng tôi sẽ liên hệ lại với Quý khách trong thời gian sớm nhất.\n\nTrân trọng cảm ơn!")
                    .references(Collections.emptyList())
                    .build();
        }

        List<Document> topDocuments = matchedDocuments.stream().limit(3).toList();

        List<TicketDto> references = topDocuments.stream()
                .map(doc -> TicketDto.builder()
                        .ticketId((String) doc.getMetadata().getOrDefault("ticketId", "N/A"))
                        .complaintContent(doc.getText())
                        .resolution((String) doc.getMetadata().getOrDefault("resolution", "N/A"))
                        .similarityScore((Double) doc.getMetadata().getOrDefault("distance", 0.0))
                        .build())
                .collect(Collectors.toList());

        String context = topDocuments.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        SystemPromptTemplate promptTemplate = new SystemPromptTemplate(SYSTEM_PROMPT_TEMPLATE);
        Message systemMessage = promptTemplate.createMessage(Map.of("context", context));
        UserMessage userMessage = new UserMessage("Khiếu nại mới của khách hàng: " + newComplaint);

        Prompt prompt = new Prompt(systemMessage, userMessage);

        // 6. Gọi ChatClient sinh email phản hồi
        String draftEmail = chatClient.prompt(prompt)
                .call()
                .content();

        return ChatbotResponse.builder()
                .draftEmail(draftEmail)
                .references(references)
                .build();
    }
}