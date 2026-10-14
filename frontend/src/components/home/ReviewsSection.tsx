import React from "react";
import { Star, ShieldCheck } from "lucide-react";

const reviews = [
  {
    id: 1,
    author: "Đoàn Tiến Dũng",
    role: "Marathon Runner / Sub-3",
    rating: 5,
    title: "Đệm đàn hồi vượt ngoài mong đợi",
    content:
      "Vector Run 01 cho cảm giác tiếp đất cực kỳ êm ái mà không bị bồng bềnh. Thanh carbon composite hỗ trợ lực đẩy rất rõ ở những km cuối.",
    model: "Vector Run 01",
  },
  {
    id: 2,
    author: "Mai Linh Chi",
    role: "Fashion Stylist",
    rating: 5,
    title: "Tối giản, đứng phom và dễ phối",
    content:
      "Court Form 04 sở hữu tỷ lệ thiết kế chuẩn mực. Chất da mịn và chi tiết đường may tỉ mỉ, diện cùng suit hay denim đều nổi bật tinh tế.",
    model: "Court Form 04",
  },
  {
    id: 3,
    author: "Trần Hoàng Nam",
    role: "Architect & Urban Walker",
    rating: 5,
    title: "Bền bỉ, bám đường tuyệt vời",
    content:
      "Sector Trail 02 đồng hành cùng tôi trong cả chuyến đi thực địa lẫn lịch trình thường nhật. Đế UltraGrip bám tốt kể cả mặt sàn trơn ướt.",
    model: "Sector Trail 02",
  },
];

export function ReviewsSection() {
  return (
    <section className="py-20 sm:py-28 bg-white text-[#111111] border-b border-[#E5E7EB]">
      <div className="max-w-[1720px] mx-auto px-6 sm:px-12">
        {/* Header */}
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-12 sm:mb-16 border-b border-[#E5E7EB] pb-6">
          <div>
            <span className="text-xs font-mono uppercase tracking-[0.2em] text-[#737985] block mb-2">
              CHƯƠNG 05 // CẢM NHẬN KHÁCH HÀNG
            </span>
            <h2 className="text-3xl sm:text-5xl font-black uppercase tracking-[-0.03em] text-[#111111]">
              ĐÁNH GIÁ XÁC THỰC
            </h2>
          </div>
          <div className="flex items-center gap-2 text-xs font-mono text-[#555A63]">
            <ShieldCheck size={16} className="text-emerald-700" />
            <span>100% ĐÁNH GIÁ TỪ KHÁCH HÀNG THỰC TẾ</span>
          </div>
        </div>

        {/* 3 Review Cards */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6 sm:gap-8">
          {reviews.map((rev) => (
            <div
              key={rev.id}
              className="bg-[#F8F9FA] border border-[#E5E7EB] rounded-2xl p-6 sm:p-8 flex flex-col justify-between space-y-6 shadow-xs hover:shadow-md transition-shadow"
            >
              <div className="space-y-4">
                {/* Rating Stars */}
                <div className="flex items-center gap-1 text-[#111111]">
                  {[...Array(rev.rating)].map((_, i) => (
                    <Star key={i} size={15} fill="currentColor" stroke="none" />
                  ))}
                </div>

                <h3 className="text-lg font-bold text-[#111111]">{rev.title}</h3>
                <p className="text-sm text-[#555A63] leading-relaxed font-normal">
                  "{rev.content}"
                </p>
              </div>

              <div className="pt-4 border-t border-[#E5E7EB] flex items-center justify-between font-mono text-xs text-[#737985]">
                <div>
                  <div className="font-bold text-[#111111]">{rev.author}</div>
                  <div className="text-[11px] text-[#888880]">{rev.role}</div>
                </div>
                <span className="text-[10px] bg-white border border-[#E5E7EB] px-2 py-1 rounded">
                  {rev.model}
                </span>
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
