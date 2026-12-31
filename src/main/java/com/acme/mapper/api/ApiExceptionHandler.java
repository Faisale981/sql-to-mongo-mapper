package com.acme.mapper.api;

import com.acme.mapper.plan.PlanNotFoundException;
import com.acme.mapper.reason.LlmException;
import com.acme.mapper.reason.PlanRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain exceptions to RFC 7807 problem responses. */
@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Unknown plan id.
     *
     * @param e the exception
     * @return a 404 problem
     */
    @ExceptionHandler(PlanNotFoundException.class)
    public ProblemDetail notFound(PlanNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /**
     * Action not allowed in the current plan state, or the collection already exists.
     *
     * @param e the exception
     * @return a 409 problem
     */
    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail conflict(IllegalStateException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /**
     * The AI could not produce a valid plan.
     *
     * @param e the exception
     * @return a 422 problem listing the validation errors
     */
    @ExceptionHandler(PlanRejectedException.class)
    public ProblemDetail rejected(PlanRejectedException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        problem.setProperty("errors", e.errors());
        return problem;
    }

    /**
     * The LLM call failed.
     *
     * @param e the exception
     * @return a 502 problem
     */
    @ExceptionHandler(LlmException.class)
    public ProblemDetail llm(LlmException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }
}
