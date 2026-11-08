package com.collabsync.backend.repository;

import com.collabsync.backend.domain.model.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    @Query("""
            select u from User u
            where lower(u.username) like lower(concat(:q, '%'))
               or lower(u.fullName) like lower(concat('%', :q, '%'))
            order by u.username
            """)
    List<User> search(String q, Pageable pageable);

    @Query("select u from User u where lower(u.username) in :usernames")
    List<User> findAllByUsernameInLowerCase(Collection<String> usernames);
}
