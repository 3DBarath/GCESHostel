package com.barath.gceshostelserver.repository

import com.barath.common.exception.NotAStudentException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.repository.CrudRepository

fun <T, ID : Any> CrudRepository<T, ID>.getOrThrow(id: ID, entityName: String = "Entity"): T {
    return findById(id).orElseThrow {
        ResourceNotFoundException(entityName, id.toString())
    }
}

fun UserRepository.getStudentOrThrow(id: String): StudentEntity {
    val user = getOrThrow(id, "User")
    return user as? StudentEntity
        ?: throw NotAStudentException(id)
}

/** Fetches a student with a PESSIMISTIC_WRITE lock so concurrent
 *  collection updates (e.g. token subscriptions) serialize per student
 *  instead of racing to insert the same join-table row. */
fun UserRepository.getStudentForUpdate(id: String): StudentEntity {
    val user = findByIdForUpdate(id).orElseThrow {
        ResourceNotFoundException("User", id)
    }
    return user as? StudentEntity
        ?: throw NotAStudentException(id)
}


fun <T, ID : Any> CrudRepository<T, ID>.findByIdOrNull(id: ID): T? {
    return findById(id).orElse(null)
}
