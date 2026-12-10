package com.splitter.expense;

import com.splitter.expense.ExpenseDtos.BalanceView;
import com.splitter.expense.ExpenseDtos.CreateExpenseRequest;
import com.splitter.expense.ExpenseDtos.ExpenseView;
import com.splitter.expense.ExpenseDtos.PageView;
import com.splitter.expense.ExpenseDtos.UpdateExpenseRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ExpenseController {

    private final ExpenseService service;

    public ExpenseController(ExpenseService service) {
        this.service = service;
    }

    @PostMapping("/groups/{groupId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseView create(@AuthenticationPrincipal Long userId, @PathVariable Long groupId,
                               @Valid @RequestBody CreateExpenseRequest req,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return service.create(groupId, userId, req, idempotencyKey);
    }

    @GetMapping("/groups/{groupId}/expenses")
    public PageView<ExpenseView> list(@AuthenticationPrincipal Long userId, @PathVariable Long groupId,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return service.list(groupId, userId, page, Math.min(size, 100));
    }

    @GetMapping("/groups/{groupId}/balances")
    public List<BalanceView> balances(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return service.balances(groupId, userId);
    }

    @PutMapping("/expenses/{expenseId}")
    public ExpenseView update(@AuthenticationPrincipal Long userId, @PathVariable Long expenseId,
                               @Valid @RequestBody UpdateExpenseRequest req) {
        return service.update(expenseId, userId, req);
    }

    @DeleteMapping("/expenses/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long expenseId) {
        service.delete(expenseId, userId);
    }
}
