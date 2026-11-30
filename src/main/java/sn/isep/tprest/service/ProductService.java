package sn.isep.tprest.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.product.ProductRequest;
import sn.isep.tprest.dto.product.ProductResponse;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.exception.ResourceNotFoundException;
import sn.isep.tprest.repository.ProductRepository;
import sn.isep.tprest.validation.FieldErrors;
import sn.isep.tprest.validation.InputRules;

/** Règles métier des produits. Un PUT invalide ou visant un produit absent ne modifie rien. */
@Service
public class ProductService {

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll() {
        return products.findAll(Sort.by("id")).stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return ProductResponse.from(load(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Validated v = validate(request);
        Product saved = products.saveAndFlush(new Product(v.name(), v.description(), v.price()));
        return ProductResponse.from(saved);
    }

    /** Un PUT ne crée jamais de produit absent (404). */
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = load(id);
        Validated v = validate(request);
        product.setName(v.name());
        product.setDescription(v.description());
        product.setPrice(v.price());
        return ProductResponse.from(products.saveAndFlush(product));
    }

    @Transactional
    public void delete(Long id) {
        if (!products.existsById(id)) {
            throw ResourceNotFoundException.product(id);
        }
        products.deleteById(id);
    }

    // ------------------------------------------------------------------

    private Product load(Long id) {
        return products.findById(id).orElseThrow(() -> ResourceNotFoundException.product(id));
    }

    private Validated validate(ProductRequest request) {
        String name = InputRules.normalizeName(request.name());
        FieldErrors errors = new FieldErrors();
        InputRules.checkName(errors, "name", name);
        InputRules.checkDescription(errors, request.description());
        InputRules.checkPrice(errors, request.price());
        errors.throwIfAny();
        // Description conservée telle quelle (jamais tronquée) ; prix ramené à 2 décimales sans arrondi.
        return new Validated(name, request.description(), InputRules.normalizePrice(request.price()));
    }

    private record Validated(String name, String description, BigDecimal price) {
    }
}
