import * as Select from "@radix-ui/react-select";
import { Check, ChevronDown, ChevronUp } from "lucide-react";
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

type Option = string | { value: string; label: string; disabled?: boolean };
type AdminSelectProps = Pick<ComponentProps<typeof Select.Root>,
  "value" | "defaultValue" | "onValueChange" | "name" | "required" | "disabled"
> & Pick<ComponentProps<typeof Select.Trigger>, "id" | "aria-label" | "aria-describedby" | "className"> & {
  options: readonly Option[];
};

export function AdminSelect({ options, id, className, "aria-label": label, "aria-describedby": description, ...props }: AdminSelectProps) {
  const items = options.map(option => typeof option === "string" ? { value: option, label: option } : option);

  return (
    <Select.Root defaultValue={items[0]?.value} {...props}>
      <Select.Trigger id={id} className={cn("admin-select-trigger", className)} aria-label={label} aria-describedby={description}>
        <Select.Value />
        <Select.Icon asChild><ChevronDown size={16} aria-hidden="true" /></Select.Icon>
      </Select.Trigger>
      <Select.Portal>
        <Select.Content className="admin-select-content" position="popper" sideOffset={6} collisionPadding={12}>
          <Select.ScrollUpButton className="admin-select-scroll"><ChevronUp size={16} aria-hidden="true" /></Select.ScrollUpButton>
          <Select.Viewport className="admin-select-viewport">
            {items.map(option => (
              <Select.Item className="admin-select-option" key={option.value} value={option.value} disabled={"disabled" in option && option.disabled}>
                <Select.ItemText>{option.label}</Select.ItemText>
                <Select.ItemIndicator className="admin-select-check"><Check size={15} aria-hidden="true" /></Select.ItemIndicator>
              </Select.Item>
            ))}
          </Select.Viewport>
          <Select.ScrollDownButton className="admin-select-scroll"><ChevronDown size={16} aria-hidden="true" /></Select.ScrollDownButton>
        </Select.Content>
      </Select.Portal>
    </Select.Root>
  );
}
