package az.bakuroses.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public final class CatalogRepositories {
  private CatalogRepositories() {
  }

  public interface ProductRepository extends JpaRepository<Product, String>, JpaSpecificationExecutor<Product> {
    @Query("select p from Product p where p.id in :ids and p.isActive = true")
    List<Product> findActiveByIdIn(Collection<String> ids);
  }

  public interface CategoryRepository extends JpaRepository<Category, String> {
    @Query("select c from Category c where c.isActive = true order by c.sortOrder asc")
    List<Category> findActiveOrdered();

    @Query("select c from Category c order by c.sortOrder asc")
    List<Category> findAllOrdered();

    Optional<Category> findBySlug(String slug);

    @Query("select p.categorySlug, count(p) from Product p where p.categorySlug is not null"
        + " and (:activeOnly = false or p.isActive = true) group by p.categorySlug")
    List<Object[]> countProductsBySlug(boolean activeOnly);
  }
}
