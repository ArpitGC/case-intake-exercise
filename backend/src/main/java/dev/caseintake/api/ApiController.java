package dev.caseintake.api;

import com.fasterxml.jackson.databind.JsonNode;
import dev.caseintake.review.ReviewStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The only way the UI reaches the data. */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final DocumentService documents;

    public ApiController(DocumentService documents) {
        this.documents = documents;
    }

    @GetMapping("/catalog")
    public JsonNode catalog() {
        return documents.rawCatalog();
    }

    @GetMapping("/documents")
    public List<DocumentService.DocumentSummary> list() {
        return documents.list();
    }

    @GetMapping("/documents/{id}")
    public DocumentService.DocumentDetail get(@PathVariable String id) {
        return documents.get(id);
    }

    @PatchMapping("/documents/{id}/cases/{caseIndex}/fields/{fieldId}")
    public ResponseEntity<ReviewStore.Decision> decide(@PathVariable String id, @PathVariable int caseIndex,
                                                       @PathVariable String fieldId,
                                                       @RequestBody DocumentService.DecisionRequest request) {
        ReviewStore.Decision d = documents.decide(id, caseIndex, fieldId, request);
        return d == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(d);
    }

    @GetMapping("/duplicates")
    public JsonNode duplicates() {
        return documents.duplicates();
    }

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(BadRequestException.class)
    public ProblemDetail badRequest(BadRequestException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
