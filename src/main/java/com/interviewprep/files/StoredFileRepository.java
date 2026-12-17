package com.interviewprep.files;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {

    /**
     * One DELETE statement in its own transaction. Two concurrent deletes of the same file: the database
     * lets exactly one of them remove the row (count 1); the other sees 0 and the service answers 404.
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from StoredFile f where f.id = :id")
    int deleteByIdReturningCount(@Param("id") Long id);
}
