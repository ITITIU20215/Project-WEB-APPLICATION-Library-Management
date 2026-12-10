package com.library.catalog.service;

import com.library.catalog.dto.AuthorRequest;
import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.CategoryRequest;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.PublisherRequest;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.entity.Author;
import com.library.catalog.entity.Category;
import com.library.catalog.entity.Publisher;
import com.library.catalog.repository.AuthorRepository;
import com.library.catalog.repository.BookRepository;
import com.library.catalog.repository.CategoryRepository;
import com.library.catalog.repository.PublisherRepository;
import com.library.common.ApiException;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F03 writes for authors, categories and publishers (staff), with the mock's codes: {@code 404 X_NOT_FOUND},
 * {@code 409 X_EXISTS} for a category or publisher name already used (F03 BR-5) and {@code 409 X_IN_USE}
 * when a book refers to it (BR-4). Names are trimmed; a blank bio or description is stored as null.
 */
@Service
@Transactional
public class CatalogWriteService {

    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final PublisherRepository publishers;
    private final BookRepository books;

    public CatalogWriteService(AuthorRepository authors, CategoryRepository categories,
            PublisherRepository publishers, BookRepository books) {
        this.authors = authors;
        this.categories = categories;
        this.publishers = publishers;
        this.books = books;
    }

    // ---------------------------------------------------------------- authors

    public AuthorResponse createAuthor(AuthorRequest request) {
        Author author = new Author();
        applyAuthor(author, request);
        return AuthorResponse.from(authors.saveAndFlush(author));
    }

    /** @throws ApiException {@code 404 AUTHOR_NOT_FOUND} */
    public AuthorResponse updateAuthor(Long id, AuthorRequest request) {
        Author author = find(authors, id, "AUTHOR", "Author");
        applyAuthor(author, request);
        return AuthorResponse.from(authors.saveAndFlush(author));
    }

    /** @throws ApiException {@code 404 AUTHOR_NOT_FOUND}, {@code 409 AUTHOR_IN_USE} */
    public void deleteAuthor(Long id) {
        Author author = find(authors, id, "AUTHOR", "Author");
        if (books.existsByAuthorsId(id)) {
            throw inUse("AUTHOR", "Author", id);
        }
        authors.delete(author);
    }

    private static void applyAuthor(Author author, AuthorRequest request) {
        author.setName(request.name().trim());
        author.setBio(request.bio() == null || request.bio().isBlank() ? null : request.bio());
    }

    // ------------------------------------------------------------- categories

    /** @throws ApiException {@code 409 CATEGORY_EXISTS} */
    public CategoryResponse createCategory(CategoryRequest request) {
        String name = request.name().trim();
        assertNameFree(categories.existsByName(name), "CATEGORY", "category", name);
        Category category = new Category();
        applyCategory(category, name, request);
        return CategoryResponse.from(saveNamed(() -> categories.saveAndFlush(category), "CATEGORY", "category",
                name));
    }

    /** @throws ApiException {@code 404 CATEGORY_NOT_FOUND}, {@code 409 CATEGORY_EXISTS} */
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = find(categories, id, "CATEGORY", "Category");
        String name = request.name().trim();
        assertNameFree(categories.existsByNameAndIdNot(name, id), "CATEGORY", "category", name);
        applyCategory(category, name, request);
        return CategoryResponse.from(saveNamed(() -> categories.saveAndFlush(category), "CATEGORY", "category",
                name));
    }

    /** @throws ApiException {@code 404 CATEGORY_NOT_FOUND}, {@code 409 CATEGORY_IN_USE} */
    public void deleteCategory(Long id) {
        Category category = find(categories, id, "CATEGORY", "Category");
        if (books.existsByCategoriesId(id)) {
            throw inUse("CATEGORY", "Category", id);
        }
        categories.delete(category);
    }

    private static void applyCategory(Category category, String name, CategoryRequest request) {
        category.setName(name);
        String description = request.description();
        category.setDescription(description == null || description.isBlank() ? null : description.trim());
    }

    // ------------------------------------------------------------- publishers

    /** @throws ApiException {@code 409 PUBLISHER_EXISTS} */
    public PublisherResponse createPublisher(PublisherRequest request) {
        String name = request.name().trim();
        assertNameFree(publishers.existsByName(name), "PUBLISHER", "publisher", name);
        Publisher publisher = new Publisher();
        publisher.setName(name);
        return PublisherResponse.from(saveNamed(() -> publishers.saveAndFlush(publisher), "PUBLISHER",
                "publisher", name));
    }

    /** @throws ApiException {@code 404 PUBLISHER_NOT_FOUND}, {@code 409 PUBLISHER_EXISTS} */
    public PublisherResponse updatePublisher(Long id, PublisherRequest request) {
        Publisher publisher = find(publishers, id, "PUBLISHER", "Publisher");
        String name = request.name().trim();
        assertNameFree(publishers.existsByNameAndIdNot(name, id), "PUBLISHER", "publisher", name);
        publisher.setName(name);
        return PublisherResponse.from(saveNamed(() -> publishers.saveAndFlush(publisher), "PUBLISHER",
                "publisher", name));
    }

    /** @throws ApiException {@code 404 PUBLISHER_NOT_FOUND}, {@code 409 PUBLISHER_IN_USE} */
    public void deletePublisher(Long id) {
        Publisher publisher = find(publishers, id, "PUBLISHER", "Publisher");
        if (books.existsByPublisherId(id)) {
            throw inUse("PUBLISHER", "Publisher", id);
        }
        publishers.delete(publisher);
    }

    // ---------------------------------------------------------------- helpers

    private static <T> T find(JpaRepository<T, Long> repository, Long id, String code, String label) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound(code + "_NOT_FOUND",
                label + " not found", Map.of("id", id)));
    }

    private static void assertNameFree(boolean taken, String code, String label, String name) {
        if (taken) {
            throw nameExists(code, label, name);
        }
    }

    /** Saves and flushes, so a name saved by someone else at the same moment is still {@code 409 X_EXISTS}. */
    private static <T> T saveNamed(Supplier<T> save, String code, String label, String name) {
        try {
            return save.get();
        } catch (DataIntegrityViolationException e) {
            throw nameExists(code, label, name);
        }
    }

    private static ApiException nameExists(String code, String label, String name) {
        return ApiException.conflict(code + "_EXISTS", "A " + label + " with this name already exists",
                Map.of("name", name));
    }

    private static ApiException inUse(String code, String label, Long id) {
        return ApiException.conflict(code + "_IN_USE", label + " is used by a book", Map.of("id", id));
    }
}
