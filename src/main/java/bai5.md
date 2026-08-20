
- **Sơ đồ luồng xử lý dữ liệu ASCII:**
```text
+------------------------+
| CSKH gửi khiếu nại mới | (POST /api/v1/crm/tickets/draft-response)
+-----------+------------+
            |
            v
+------------------------+
|   TicketRagService     |
+-----------+------------+
            |
            v
+------------------------+
| OpenAI Embedding Model | (Vector hóa khiếu nại: text-embedding-3-small)
+-----------+------------+
            |
            v
+------------------------+
| PostgreSQL (pgvector)  | (Similarity Search: topK=3, similarityThreshold=0.6)
+-----------+------------+
            |
            +------------------------------------+
            |                                    |
     [Có kết quả (>=0.6)]             [Không có kết quả / Trống]
            |                                    |
            v                                    v
+------------------------+             +-------------------------------+
| Ghép Context & Prompt  |             | KIỂM TRA PHÒNG THỦ:           |
+-----------+------------+             | Không gọi ChatModel (LLM).    |
            |                          | Trả về ChatbotResponse thông  |
            v                          | báo chuyển tiếp chuyên viên,  |
+------------------------+             | references = List.of()        |
|     ChatModel LLM      |             +---------------+---------------+
|   (Soạn Draft Email)   |                             |
+-----------+------------+                             |
            |                                          |
            v                                          |
+------------------------------------------------------+
| Trả về ChatbotResponse (draftEmail + List<TicketDto>)


2.Giải pháp thiết kế phòng thủ dữ liệu.
Ngắt gọi LLM khi dữ liệu trống: Sau khi truy vấn từ VectorStore, nếu danh sách trả về rỗng (tức không có ticket tương đồng nào thỏa mãn ngưỡng >= 0.6), service sẽ lập tức ngắt luồng và trả về đối tượng ChatbotResponse với nội dung phản hồi tiêu chuẩn và references rỗng. Việc này giúp tiết kiệm token/chi phí API và loại bỏ hoàn toàn khả năng AI bịa đặt giải pháp (Hallucination).

Tối ưu hóa Transaction: Đánh dấu @Transactional(readOnly = true) tại service để Hibernate tối ưu bộ nhớ đệm (không cần snapshot kiểm tra thay đổi dirty check) và tối ưu hóa kết nối cơ sở dữ liệu khi đọc dữ liệu vector.
3.Giải trình chi tiết luồng xử lý và tối ưu hóa transaction.
\Tối ưu Transaction (@Transactional(readOnly = true)): Đảm bảo session cơ sở dữ liệu được quản lý ở chế độ chỉ đọc. Điều này giúp JDBC Driver và Postgres tối ưu hóa bộ nhớ cấp phát cho câu lệnh truy vấn vector và vô hiệu hóa cơ chế dirty checking của JPA, nâng cao hiệu năng phản hồi cho hệ thống.

Đảm bảo tính trọn vẹn nghiệp vụ: Controller nhận request qua method POST /api/v1/crm/tickets/draft-response, chuyển dữ liệu qua TicketRagService xử lý tuần tự qua pipeline RAG, tách bạch rõ ràng giữa xử lý logic nghiệp vụ và trả dữ liệu ra DTO theo chuẩn RESTful.

