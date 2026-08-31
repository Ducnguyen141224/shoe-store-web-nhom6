import type { DemoOrder, Product } from "@/types/product";

const commonSizes = [36, 37, 38, 39, 40, 41, 42, 43, 44];

export const products: Product[] = [
  { id: 1, name: "Vector Run 01", slug: "vector-run-01", category: "Giày chạy bộ", gender: "Unisex", price: 1490000, oldPrice: 1690000, status: "new", imageIndex: 0, colors: [{ name: "Trắng Cobalt", value: "#1746E0" }, { name: "Trắng", value: "#F2F2EF" }], sizes: commonSizes, unavailableSizes: [36, 44], stock: 27, description: "Đệm êm và thân giày thoáng khí cho nhịp chạy hằng ngày.", material: "Mesh kỹ thuật, EVA và cao su" },
  { id: 2, name: "Sector Trail 02", slug: "sector-trail-02", category: "Giày thể thao", gender: "Nam", price: 1790000, status: "bestseller", imageIndex: 1, colors: [{ name: "Đen", value: "#17181A" }, { name: "Graphite", value: "#555A63" }], sizes: commonSizes, unavailableSizes: [37, 38], stock: 18, description: "Đế bám đa hướng và phom chunky chắc chắn cho đường phố.", material: "Mesh, suede tổng hợp và cao su gai" },
  { id: 3, name: "Aero Mesh 03", slug: "aero-mesh-03", category: "Giày chạy bộ", gender: "Nữ", price: 1590000, status: "new", imageIndex: 2, colors: [{ name: "Bạc", value: "#BFC4CC" }, { name: "Xám", value: "#777D86" }], sizes: commonSizes, unavailableSizes: [42, 43, 44], stock: 34, description: "Cấu trúc mesh nhẹ, linh hoạt và phản hồi nhanh khi tăng tốc.", material: "Mesh thoáng khí và foam phản hồi" },
  { id: 4, name: "Court Form 04", slug: "court-form-04", category: "Giày thời trang", gender: "Unisex", price: 1390000, status: "bestseller", imageIndex: 3, colors: [{ name: "Trắng ngà", value: "#E9E6DC" }, { name: "Trắng", value: "#F7F7F5" }], sizes: commonSizes, unavailableSizes: [36, 41], stock: 22, description: "Phom court tối giản với tỷ lệ đế dày vừa phải, dễ phối đồ.", material: "Da tổng hợp và cao su cupsole" },
  { id: 5, name: "Velocity Grid", slug: "velocity-grid", category: "Giày chạy bộ", gender: "Nam", price: 1890000, oldPrice: 2190000, status: "sale", imageIndex: 0, colors: [{ name: "Cobalt", value: "#1746E0" }, { name: "Đen", value: "#141519" }], sizes: commonSizes, unavailableSizes: [39], stock: 15, description: "Đệm kép cho các buổi chạy tempo và quãng đường dài.", material: "Jacquard mesh, TPU và foam kép" },
  { id: 6, name: "Metro Chunk", slug: "metro-chunk", category: "Giày thời trang", gender: "Nữ", price: 1690000, status: "standard", imageIndex: 1, colors: [{ name: "Đen", value: "#17181A" }, { name: "Xám", value: "#6E7279" }], sizes: commonSizes, unavailableSizes: [43, 44], stock: 29, description: "Khối đế mạnh, thân giày ôm gọn cho phong cách city utility.", material: "Mesh, nubuck tổng hợp và EVA" },
  { id: 7, name: "Studio Silver", slug: "studio-silver", category: "Giày thể thao", gender: "Nữ", price: 1750000, status: "new", imageIndex: 2, colors: [{ name: "Bạc", value: "#C5C9D0" }, { name: "Trắng", value: "#F5F5F3" }], sizes: commonSizes, unavailableSizes: [36, 37], stock: 12, description: "Bề mặt ánh bạc tinh tế, cân bằng giữa hiệu năng và thời trang.", material: "Mesh ánh kim và cao su nhẹ" },
  { id: 8, name: "Everyday Court", slug: "everyday-court", category: "Giày thời trang", gender: "Nam", price: 1290000, oldPrice: 1490000, status: "sale", imageIndex: 3, colors: [{ name: "Kem", value: "#E7E2D6" }, { name: "Trắng", value: "#F8F8F6" }], sizes: commonSizes, unavailableSizes: [40], stock: 41, description: "Đôi giày court gọn gàng cho lịch trình hằng ngày.", material: "Da tổng hợp mềm và cao su" },
  { id: 9, name: "Pace Control", slug: "pace-control", category: "Giày chạy bộ", gender: "Unisex", price: 1990000, status: "bestseller", imageIndex: 0, colors: [{ name: "Trắng Cobalt", value: "#1746E0" }, { name: "Xám", value: "#8A9098" }], sizes: commonSizes, unavailableSizes: [36, 42], stock: 19, description: "Đế rocker chuyển bước mượt và ổn định trong nhịp chạy dài.", material: "Engineered mesh và foam rocker" },
  { id: 10, name: "Night Shift", slug: "night-shift", category: "Giày thể thao", gender: "Nam", price: 1650000, status: "standard", imageIndex: 1, colors: [{ name: "Đen", value: "#121316" }, { name: "Cobalt", value: "#1746E0" }], sizes: commonSizes, unavailableSizes: [38, 44], stock: 24, description: "Phom trail thành thị với độ bám tốt trong nhiều điều kiện.", material: "Ripstop, mesh và cao su carbon" },
  { id: 11, name: "Silver Relay", slug: "silver-relay", category: "Giày chạy bộ", gender: "Nữ", price: 1850000, status: "new", imageIndex: 2, colors: [{ name: "Bạc", value: "#BEC2C9" }, { name: "Xám lạnh", value: "#8A8F97" }], sizes: commonSizes, unavailableSizes: [41, 44], stock: 17, description: "Tỷ trọng nhẹ và thân giày mềm cho chuyển động linh hoạt.", material: "Open mesh và foam mật độ thấp" },
  { id: 12, name: "Low Form Mono", slug: "low-form-mono", category: "Giày thời trang", gender: "Unisex", price: 1450000, status: "standard", imageIndex: 3, colors: [{ name: "Trắng ngà", value: "#EBE8DF" }, { name: "Đen", value: "#18191B" }], sizes: commonSizes, unavailableSizes: [37], stock: 31, description: "Tỷ lệ tối giản, bề mặt sạch và độ êm vừa đủ cho cả ngày.", material: "Da tổng hợp và đế cao su đúc" },
];

export const orders: DemoOrder[] = [
  { code: "SLV-260831", customer: "Nguyễn Minh Anh", date: "31/08/2026", items: 2, total: 3280000, status: "Đang giao hàng" },
  { code: "SLV-260829", customer: "Trần Quốc Bảo", date: "29/08/2026", items: 1, total: 1490000, status: "Đã xác nhận" },
  { code: "SLV-260824", customer: "Lê Hoàng Yến", date: "24/08/2026", items: 3, total: 4630000, status: "Hoàn thành" },
  { code: "SLV-260820", customer: "Phạm Gia Huy", date: "20/08/2026", items: 1, total: 1750000, status: "Chờ xác nhận" },
  { code: "SLV-260818", customer: "Võ Thảo Vy", date: "18/08/2026", items: 2, total: 2940000, status: "Đã hủy" },
];

export const formatPrice = (value: number) => `${new Intl.NumberFormat("vi-VN").format(value)}đ`;

export const findProduct = (slug: string) => products.find((product) => product.slug === slug);
