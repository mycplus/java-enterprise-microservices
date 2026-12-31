package com.mycplus.platform.product.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Spring Data JPA queries for the product adapter.
 *
 * <p>The page query fetches the category in the same statement as the page. The count query has
 * no fetch join, and the category filter uses the existing category index.
 */
public interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {

    @Query("""
            select p from ProductEntity p join fetch p.category
            where p.id = :id
            """)
    Optional<ProductEntity> findWithCategoryById(@Param("id") UUID id);

    @Query("select p from ProductEntity p join fetch p.category")
    List<ProductEntity> findAllWithCategory();

    @Query(value = """
            select p from ProductEntity p join fetch p.category
            where p.status = 'ACTIVE'
              and (:search = ''
                or locate(:search, lower(p.name)) > 0
                or locate(:search, lower(p.sku)) > 0)
            """, countQuery = """
            select count(p) from ProductEntity p
            where p.status = 'ACTIVE'
              and (:search = ''
                or locate(:search, lower(p.name)) > 0
                or locate(:search, lower(p.sku)) > 0)
            """)
    Page<ProductEntity> searchActive(@Param("search") String search, Pageable pageable);

    @Query(value = """
            select p from ProductEntity p join fetch p.category
            where p.status = 'ACTIVE'
              and (:search = '' or locate(:search, lower(p.name)) > 0)
            """, countQuery = """
            select count(p) from ProductEntity p
            where p.status = 'ACTIVE'
              and (:search = '' or locate(:search, lower(p.name)) > 0)
            """)
    Page<ProductEntity> searchActiveByName(@Param("search") String search, Pageable pageable);

    @Query(value = """
            select p from ProductEntity p join fetch p.category
            where p.status = 'ACTIVE'
              and p.category.id in :categoryIds
              and (:search = ''
                or locate(:search, lower(p.name)) > 0
                or locate(:search, lower(p.sku)) > 0)
            """, countQuery = """
            select count(p) from ProductEntity p
            where p.status = 'ACTIVE'
              and p.category.id in :categoryIds
              and (:search = ''
                or locate(:search, lower(p.name)) > 0
                or locate(:search, lower(p.sku)) > 0)
            """)
    Page<ProductEntity> searchActiveInCategories(
            @Param("search") String search,
            @Param("categoryIds") Set<UUID> categoryIds,
            Pageable pageable);

    @Query(value = """
            select p from ProductEntity p join fetch p.category
            where p.status = 'ACTIVE'
              and p.category.id in :categoryIds
              and (:search = '' or locate(:search, lower(p.name)) > 0)
            """, countQuery = """
            select count(p) from ProductEntity p
            where p.status = 'ACTIVE'
              and p.category.id in :categoryIds
              and (:search = '' or locate(:search, lower(p.name)) > 0)
            """)
    Page<ProductEntity> searchActiveInCategoriesByName(
            @Param("search") String search,
            @Param("categoryIds") Set<UUID> categoryIds,
            Pageable pageable);
}
