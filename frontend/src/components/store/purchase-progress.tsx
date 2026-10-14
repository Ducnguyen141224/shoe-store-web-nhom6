import { Check } from "lucide-react";

const steps = ["Giỏ hàng", "Giao hàng", "Hoàn tất"] as const;

export function PurchaseProgress({ current }: { current: 0 | 1 | 2 }) {
  return (
    <nav className="purchase-progress" aria-label="Tiến trình đặt hàng">
      <ol>
        {steps.map((step, index) => (
          <li key={step} className={index === current ? "is-current" : index < current ? "is-complete" : ""} aria-current={index === current ? "step" : undefined}>
            <span className="purchase-step-mark" aria-hidden="true">{index < current ? <Check size={15} /> : index + 1}</span>
            <span>{step}</span>
          </li>
        ))}
      </ol>
    </nav>
  );
}
