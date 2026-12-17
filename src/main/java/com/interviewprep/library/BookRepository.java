package com.interviewprep.library;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    boolean existsByIsbn(String isbn);

    boolean existsByIsbnAndIdNot(String isbn, Long id);

    /**
     * Atomic check-and-set: only marks the book as borrowed if nobody holds it.
     * The database applies the WHERE and the SET as one step, so of two concurrent borrows
     * exactly one sees 1 row updated and the other sees 0.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Book b set b.borrowedBy = :memberId, b.borrowedAt = :now where b.id = :id and b.borrowedBy is null")
    int borrowIfAvailable(@Param("id") Long id, @Param("memberId") String memberId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Book b set b.borrowedBy = null, b.borrowedAt = null where b.id = :id and b.borrowedBy is not null")
    int returnIfBorrowed(@Param("id") Long id);

    /** Deletes only an available book, in one statement, so a borrow can't slip in between check and delete. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Book b where b.id = :id and b.borrowedBy is null")
    int deleteIfAvailable(@Param("id") Long id);
}
