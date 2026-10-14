import { cva, type VariantProps } from "class-variance-authority";
import type { ButtonHTMLAttributes } from "react";
import { cn } from "@/lib/utils";

const buttonVariants = cva(
  "inline-flex min-h-11 items-center justify-center gap-2 whitespace-nowrap rounded-lg px-5 text-sm font-bold transition-[background-color,color,border-color,transform] duration-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--cobalt)] focus-visible:ring-offset-2 disabled:pointer-events-none disabled:opacity-45 active:scale-[0.98]",
  {
    variants: {
      variant: {
        primary: "bg-[var(--carbon)] text-[var(--lab-white)] hover:bg-[var(--cobalt)] hover:text-[var(--cobalt-ink)]",
        cobalt: "bg-[var(--cobalt)] text-[var(--cobalt-ink)] hover:bg-[var(--cobalt-hover)]",
        secondary: "bg-[var(--surface)] text-[var(--carbon)] hover:bg-[var(--rule)]",
        outline: "border border-[var(--rule)] bg-[var(--lab-white)] text-[var(--carbon)] hover:border-[var(--carbon)]",
        ghost: "text-[var(--carbon)] hover:bg-[var(--surface)]",
        danger: "bg-[var(--danger)] text-[var(--danger-ink)] hover:brightness-90",
      },
      size: {
        default: "h-11",
        lg: "h-13 px-6 text-base",
        icon: "size-11 p-0",
        sm: "h-9 min-h-9 px-3 text-xs",
      },
    },
    defaultVariants: { variant: "primary", size: "default" },
  },
);

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & VariantProps<typeof buttonVariants>;

export function Button({ className, variant, size, type = "button", ...props }: ButtonProps) {
  return <button type={type} className={cn(buttonVariants({ variant, size }), className)} {...props} />;
}

export { buttonVariants };
