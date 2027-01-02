package dev.miacademia.spares.web;

import dev.miacademia.spares.order.OrderNotFoundException;
import dev.miacademia.spares.order.OrderNotPendingException;
import dev.miacademia.spares.order.UnknownPartException;
import dev.miacademia.spares.part.ImportException;
import dev.miacademia.spares.part.NotEnoughStockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

    @ExceptionHandler(OrderNotFoundException.class)
    ProblemDetail notFound(OrderNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({OrderNotPendingException.class, NotEnoughStockException.class})
    ProblemDetail conflict(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail changedMeanwhile(OptimisticLockingFailureException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Otra persona ha cambiado lo mismo. Vuelve a intentarlo");
    }

    @ExceptionHandler(UnknownPartException.class)
    ProblemDetail unknownPart(UnknownPartException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler(ImportException.class)
    ProblemDetail importFailed(ImportException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
        problem.setProperty("line", e.getLine());
        return problem;
    }
}
