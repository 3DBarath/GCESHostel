package com.barath.gceshostelserver.repository

import com.barath.common.exception.NotAStudentException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.repository.CrudRepository

/**
 * Extension functions for repositories to reduce boilerplate and enforce consistent error handling.
 */

/**
 * Finds an entity by ID or throws ResourceNotFoundException.
 * Replaces the common pattern: findById(id).orElseThrow { Exception("Not found") }
 *
 * @param id The entity ID
 * @param entityName Human-readable entity name for error messages
 * @return The found entity
 * @throws ResourceNotFoundException if the entity is not found
 */
fun <T, ID : Any> CrudRepository<T, ID>.getOrThrow(id: ID, entityName: String = "Entity"): T {
    return findById(id).orElseThrow {
        ResourceNotFoundException(entityName, id.toString())
    }
}

/**
 * Finds a user and verifies it's a StudentEntity.
 * Commonly used pattern in controllers that need student-specific operations.
 *
 * @param id The student ID
 * @return The StudentEntity
 * @throws ResourceNotFoundException if user not found
 * @throws NotAStudentException if user is not a student
 */
fun UserRepository.getStudentOrThrow(id: String): StudentEntity {
    val user = getOrThrow(id, "User")
    return user as? StudentEntity
        ?: throw NotAStudentException(id)
}

/**
 * Safe optional retrieval that returns null instead of Optional.empty()
 * Replaces: findById(id).orElse(null)
 *
 * @param id The entity ID
 * @return The entity or null
 */
fun <T, ID : Any> CrudRepository<T, ID>.findByIdOrNull(id: ID): T? {
    return findById(id).orElse(null)
}
