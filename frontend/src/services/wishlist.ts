import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiRequest } from "@/services/http";
type Wish = { id: string; name: string; slug: string; price: string };
export function useWishlist() {
  const client = useQueryClient();
  const query = useQuery({ queryKey: ["wishlist"], queryFn: () => apiRequest<Wish[]>("/wishlist"), retry: false });
  const mutation = useMutation({ mutationFn: ({ id, add }: { id: number; add: boolean }) => apiRequest("/wishlist/" + id, { method: add ? "PUT" : "DELETE" }),
    onSuccess: () => client.invalidateQueries({ queryKey: ["wishlist"] }) });
  return { ...query, toggle: mutation.mutateAsync, pending: mutation.isPending, mutationError: mutation.error };
}
