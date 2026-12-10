package com.example.creditpayment.adapters.in.web;

import com.example.creditpayment.application.usecase.CreditQueryUseCase;
import com.example.creditpayment.application.usecase.PaymentResult;
import com.example.creditpayment.application.usecase.RegisterPaymentCommand;
import com.example.creditpayment.application.usecase.RegisterPaymentUseCase;
import com.example.creditpayment.config.AppConfig;
import com.example.creditpayment.domain.model.Channel;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/credits", "/creditos"})
public class CreditController {

    private final RegisterPaymentUseCase registerPayment;
    private final CreditQueryUseCase queries;

    public CreditController(RegisterPaymentUseCase registerPayment, CreditQueryUseCase queries) {
        this.registerPayment = registerPayment;
        this.queries = queries;
    }

    @PostMapping({"/{number}/payments", "/{number}/pagos"})
    public ResponseEntity<PaymentResponse> register(@PathVariable("number") String creditNumber,
                                                    @Valid @RequestBody PaymentRequest request,
                                                    HttpServletRequest http) {
        Channel authenticated = (Channel) http.getAttribute(ChannelAuthenticationFilter.CHANNEL_ATTRIBUTE);
        if (authenticated != request.channel()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "The token does not belong to the channel");
        }
        PaymentResult result = registerPayment.register(new RegisterPaymentCommand(creditNumber, request.channel(),
                request.channelReference(), new BigDecimal(request.amount()).setScale(2),
                request.sourceAccount(), request.extraPaymentType()));
        // A replay returns the original payment untouched, so 200 distinguishes it from a new 201.
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(PaymentResponse.from(result.payment()));
    }

    @GetMapping("/{number}")
    public CreditResponse getCredit(@PathVariable("number") String creditNumber) {
        return CreditResponse.from(queries.getCredit(creditNumber));
    }

    @GetMapping({"/{number}/payments", "/{number}/pagos"})
    public List<PaymentResponse> listPayments(
            @PathVariable("number") String creditNumber,
            @RequestParam(value = "desde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @RequestParam(value = "hasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "desde must not be after hasta");
        }
        Instant start = from == null ? Instant.EPOCH : from.atStartOfDay(AppConfig.BUSINESS_ZONE).toInstant();
        Instant end = to == null ? Instant.parse("9999-01-01T00:00:00Z")
                : to.plusDays(1).atStartOfDay(AppConfig.BUSINESS_ZONE).toInstant();
        return queries.listPayments(creditNumber, start, end).stream().map(PaymentResponse::from).toList();
    }
}
