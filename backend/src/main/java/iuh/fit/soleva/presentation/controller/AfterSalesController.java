package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AfterSalesDtos.*;
import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.service.AfterSalesService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/v1") @RequiredArgsConstructor
public class AfterSalesController {
    private final AfterSalesService service;
    private final CatalogImageStorage storage;
    @GetMapping("/me/orders/{id}/after-sales-options")
    public Options options(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user){return service.options(id,user.id());}
    @GetMapping("/me/after-sales")
    public PageResponse<View> mine(@AuthenticationPrincipal AccountPrincipal user,@RequestParam(required=false) Long orderId,
            @RequestParam(defaultValue="") String type,@RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(user.id(),false,orderId,type,status,page,size);}
    @PostMapping(value="/me/after-sales/evidence-images", consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.CREATED)
    public UploadedEvidence uploadEvidence(@RequestParam("file") MultipartFile file){
        var stored=storage.storeEvidenceImage(file);
        return new UploadedEvidence(stored.key(),"/api/v1/media/"+stored.key(),stored.width(),stored.height(),stored.byteSize());
    }
    @PostMapping("/me/after-sales") @ResponseStatus(HttpStatus.CREATED)
    public View create(@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Create request){return service.create(user.id(),request);}
    @PostMapping("/me/after-sales/{id}/withdraw")
    public View withdraw(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Withdraw request){return service.withdraw(id,user.id(),request.version());}
    @PostMapping("/me/after-sales/{id}/shipment")
    public View shipment(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Shipment request){return service.submitReturnShipment(id,user.id(),request);}
    @GetMapping("/admin/after-sales")
    public PageResponse<View> list(@AuthenticationPrincipal AccountPrincipal user,@RequestParam(required=false) Long orderId,
            @RequestParam(defaultValue="") String type,@RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(user.id(),true,orderId,type,status,page,size);}
    @PostMapping("/admin/after-sales/{id}/process")
    public View process(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Decision request){return service.process(id,user.id(),request);}
    @PostMapping("/admin/after-sales/{id}/quick-complete")
    public View quickComplete(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody QuickComplete request){return service.quickComplete(id,user.id(),request);}
    @GetMapping("/admin/after-sales/refunds")
    public PageResponse<RefundView> refunds(@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size){return service.refunds(status,page,size);}
    @GetMapping("/admin/after-sales/pending-counts")
    public PendingCounts pendingCounts(){return service.pendingCounts();}
}
