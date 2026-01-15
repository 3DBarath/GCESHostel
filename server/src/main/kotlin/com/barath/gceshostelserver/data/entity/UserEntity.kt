package com.barath.gceshostelserver.data.entity

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import jakarta.persistence.*


@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type"
)
@JsonSubTypes(
    JsonSubTypes.Type(value = StudentEntity::class, name = "student"),
    JsonSubTypes.Type(value = AdminEntity::class, name = "admin"),
    JsonSubTypes.Type(value = StaffEntity::class, name = "staff")
)
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.JOINED)
abstract class UserEntity(
    @Id val id: String,
    val name: String
)


@Entity
@Table(name = "students")
@PrimaryKeyJoinColumn(name = "user_id")
open class StudentEntity(
    id: String,
    name: String,
    val dept: String,
    val year: Int,
    val gender: String,
    var attendance: Boolean
) : UserEntity(id, name)

@Entity
@Table(name = "admins")
@PrimaryKeyJoinColumn(name = "student_id")
open class AdminEntity(
    id: String,
    name: String,
    dept: String,
    year: Int,
    gender: String,
    attendance: Boolean,
    val level: String
) : StudentEntity(id, name, dept, year, gender, attendance)

@Entity
@Table(name = "staffs")
@PrimaryKeyJoinColumn(name = "user_id")
open class StaffEntity(
    id: String,
    name: String
) : UserEntity(id, name)