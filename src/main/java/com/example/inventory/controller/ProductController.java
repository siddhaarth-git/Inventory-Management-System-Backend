package com.example.inventory.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.example.inventory.entity.Product;
import com.example.inventory.repository.ProductRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    // ✅ Get all products with optional search + pagination
    @GetMapping
    public Page<Product> getAllProducts(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);

        if (search == null || search.isEmpty()) {
            return productRepository.findAll(pageable); // returns Page<Product>
        }

        String searchUpper = search.toUpperCase();
        List<Product> filtered = productRepository.findAll().stream()
                .filter(p -> p.getName().toUpperCase().contains(searchUpper)
                        || p.getCategory().toUpperCase().contains(searchUpper))
                .toList();

        // manually paginate filtered list
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());

        return new org.springframework.data.domain.PageImpl<>(filtered.subList(start, end), pageable, filtered.size());
    }

    // ✅ Get product by ID
    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(@PathVariable Long id) {
        return productRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // ✅ Inventory summary
    @GetMapping("/summary")
    public Map<String, Object> getInventorySummary() {
        List<Product> products = productRepository.findAll();
        int totalProducts = products.size();
        double totalValue = products.stream().mapToDouble(p -> p.getPrice() * p.getStockQuantity()).sum();
        Map<String, Object> summary = new HashMap<>();
        summary.put("totalProducts", totalProducts);
        summary.put("totalValue", totalValue);
        return summary;
    }

    // ✅ Add new product
    @PostMapping
    public Product createProduct(@RequestBody Product product) {
        Product saved = productRepository.save(product);
        checkStock(saved);
        return saved;
    }

    // ✅ Bulk insert
    @PostMapping("/bulk")
    public List<Product> createProducts(@RequestBody List<Product> products) {
        return productRepository.saveAll(products);
    }

    // ✅ Update product
    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(@PathVariable Long id, @RequestBody Product productDetails) {
        return productRepository.findById(id)
                .map(existingProduct -> {
                    existingProduct.setName(productDetails.getName());
                    existingProduct.setCategory(productDetails.getCategory());
                    existingProduct.setPrice(productDetails.getPrice());
                    existingProduct.setStockQuantity(productDetails.getStockQuantity());
                    existingProduct.setThreshold(productDetails.getThreshold());
                    Product updated = productRepository.save(existingProduct);
                    checkStock(updated);
                    return ResponseEntity.ok(updated);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // ✅ Delete product
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        return productRepository.findById(id)
                .map(product -> {
                    productRepository.delete(product);
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // ✅ Get low-stock products
    @GetMapping("/low-stock")
    public List<Product> getLowStockProducts() {
        return productRepository.findAll().stream()
                .filter(p -> p.getStockQuantity() <= p.getThreshold())
                .toList();
    }

    // ✅ Check stock and print alert
    private void checkStock(Product product) {
        if (product.getStockQuantity() <= product.getThreshold()) {
            System.out.println("⚠ Stock low for product: " + product.getName()
                    + " (Qty: " + product.getStockQuantity() + ")");
        }
    }
}
