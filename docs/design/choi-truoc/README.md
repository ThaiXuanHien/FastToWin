# Chơi trước, đăng ký sau – bản vẽ (ADR 0005)

Theo design system A1 "Ngày nắng" (`a1.css` chép kèm để board mở độc lập). Dựng lại: `node docs/design/choi-truoc/src/build.mjs`,
chụp: `node docs/design/card-events/src/shot.mjs <jobs.json>`.

| Ô | Nội dung |
|---|---|
| 1 | Màn chào khi chưa đăng nhập: mascot, **CHƠI NGAY** (vàng, to), "Đã có tài khoản? Đăng nhập", dòng "Chơi thử không cần tài khoản" |
| 2 | Sảnh khách: kỷ lục luyện tập lưu trên máy, 4 chế độ luyện tập, thẻ khoá "Đấu với người thật", nút ĐĂNG KÝ góc trên |
| 3 | Sheet mời đăng ký sau ván luyện tập đầu tiên (nhắc lại sau ván 3, tối đa 2 lần/ngày): 4 lợi ích, TẠO TÀI KHOẢN, Đăng nhập, Để sau |
| 4 | Sheet "Cần tài khoản để …" khi bấm chức năng cần tài khoản (ví dụ Bang); biểu tượng và câu chữ đổi theo chức năng |
| 5 | Form tạo tài khoản mới: thẻ xanh "Chúng tôi chỉ cần email", bỏ giới tính và ô nhập lại mật khẩu, biệt danh gợi ý, avatar mặc định là mascot Tia |
| 6 | Đợt B (làm sau): đăng nhập một chạm Apple + Google trên iOS, email bên dưới |

Mọi icon là Material Symbols Rounded có `aria-hidden`; trạng thái khoá luôn có chữ, không chỉ dựa vào màu. Cỡ màn 360dp.
