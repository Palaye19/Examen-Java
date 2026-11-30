package sn.isep.tprest.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sn.isep.tprest.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
