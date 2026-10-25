export interface HeroSlide {
  id: string;
  category: string;
  title: [string, string];
  description: string;
  image: string;
  mobileImage: string;
  preview: string;
  previewMobile: string;
  previewPosition: number;
  focalY?: number;
  alt: string;
  href: string;
}

export const heroSlides: HeroSlide[] = [
  {
    id: "city",
    category: "GIÀY THỜI TRANG",
    title: ["Giày cho", "nhịp phố."],
    description: "Đường nét tối giản. Phong cách của riêng bạn. Khám phá những đôi sneaker dành cho mỗi ngày xuống phố.",
    image: "/images/home/hero/soleva-city-desktop.webp",
    mobileImage: "/images/home/hero/soleva-city-mobile.webp",
    preview: "/images/home/hero/soleva-city-preview.webp",
    previewMobile: "/images/home/hero/soleva-city-preview-mobile.webp",
    previewPosition: 0.6,
    alt: "Sneaker trắng với điểm nhấn xanh lá trên bậc thềm đá giữa phố",
    href: "/san-pham?danh-muc=thoi-trang",
  },
  {
    id: "court",
    category: "GIÀY CHẠY BỘ",
    title: ["Theo từng", "nhịp chạy."],
    description: "Từ bước khởi động đến cung đường mới. Tìm đôi giày đồng hành cùng nhịp chuyển động của bạn.",
    image: "/images/home/hero/soleva-court-desktop.webp",
    mobileImage: "/images/home/hero/soleva-court-mobile.webp",
    preview: "/images/home/hero/soleva-court-preview.webp",
    previewMobile: "/images/home/hero/soleva-court-preview-mobile.webp",
    previewPosition: 0.19,
    alt: "Giày chạy bộ trắng bạc và xanh cobalt trên sân thể thao đô thị",
    href: "/san-pham?danh-muc=chay-bo",
  },
  {
    id: "studio",
    category: "GIÀY NỮ",
    title: ["Một chút màu.", "Một chất riêng."],
    description: "Những gam màu dịu nhẹ cho một ngày đầy cảm hứng. Phối theo cách bạn thích, bước theo cách bạn muốn.",
    image: "/images/home/hero/soleva-studio-desktop.webp",
    mobileImage: "/images/home/hero/soleva-studio-mobile.webp",
    preview: "/images/home/hero/soleva-studio-preview.webp",
    previewMobile: "/images/home/hero/soleva-studio-preview-mobile.webp",
    previewPosition: 0.62,
    alt: "Sneaker trắng hồng pastel và xanh mint trên bục đá trong studio",
    href: "/san-pham?gioi-tinh=nu",
  },
  {
    id: "track",
    category: "GIÀY THỂ THAO",
    title: ["Sẵn sàng", "bứt phá."],
    description: "Mang tinh thần thể thao vào từng bước chân. Khám phá những thiết kế nổi bật cho ngày luôn chuyển động.",
    image: "/images/home/hero/soleva-track-desktop.webp",
    mobileImage: "/images/home/hero/soleva-track-mobile.webp",
    preview: "/images/home/hero/soleva-track-preview.webp",
    previewMobile: "/images/home/hero/soleva-track-preview-mobile.webp",
    previewPosition: 0.58,
    alt: "Giày thể thao xanh lime trên đường chạy đỏ dưới nắng chiều",
    href: "/san-pham?danh-muc=the-thao",
  },
  {
    id: "campaign",
    category: "GIÀY NAM",
    title: ["Bước ra phố.", "Theo cách bạn."],
    description: "Một đôi giày, nhiều cách thể hiện. Hoàn thiện bản phối mỗi ngày với bộ sưu tập giày nam SOLEVA.",
    image: "/images/home/hero/soleva-city-crosswalk.jpg",
    mobileImage: "/images/home/hero/soleva-city-crosswalk.jpg",
    preview: "/images/home/hero/soleva-city-crosswalk.jpg",
    previewMobile: "/images/home/hero/soleva-city-crosswalk.jpg",
    previewPosition: 0.5,
    focalY: 0.68,
    alt: "Sneaker màu kem đế nâu bước qua vạch sang đường giữa phố",
    href: "/san-pham?gioi-tinh=nam",
  },
];
