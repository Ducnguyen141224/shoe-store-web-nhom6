package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.dto.StaffDtos.*;
import iuh.fit.soleva.core.service.StaffAdminService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/admin/staff") @RequiredArgsConstructor
public class StaffAdminController {
    private final StaffAdminService staff;
    @GetMapping public PageResponse<View> list(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) { return staff.list(q,status,page,size); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public View create(@Valid @RequestBody Create request,@AuthenticationPrincipal AccountPrincipal actor) { return staff.create(request,actor.id()); }
    @PatchMapping("/{id}") public View update(@PathVariable long id,@Valid @RequestBody Update request,@AuthenticationPrincipal AccountPrincipal actor) { return staff.update(id,request,actor.id()); }
    @PostMapping("/{id}/password") public View password(@PathVariable long id,@Valid @RequestBody Password request,@AuthenticationPrincipal AccountPrincipal actor) { return staff.password(id,request,actor.id()); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id,@RequestParam long version,@AuthenticationPrincipal AccountPrincipal actor) { staff.delete(id,version,actor.id()); }
}
