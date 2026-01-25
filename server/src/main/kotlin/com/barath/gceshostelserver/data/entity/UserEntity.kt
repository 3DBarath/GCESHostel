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
    var attendance: Boolean = true,
    val admin_level: String,
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "student_active_tokens",
        joinColumns = [JoinColumn(name = "student_id")],
        inverseJoinColumns = [JoinColumn(name = "token_key")]
    )
    var activeTokens: MutableSet<MenuTokenEntity> = mutableSetOf(),

    @ElementCollection
    @CollectionTable(name = "student_permanent_subscriptions", joinColumns = [JoinColumn(name = "student_id")])
    @Column(name = "token_key")
    var permanentTokens: MutableSet<String> = mutableSetOf()
) : UserEntity(id, name)


@Entity
@Table(name = "staffs")
@PrimaryKeyJoinColumn(name = "user_id")
open class StaffEntity(
    id: String,
    name: String
) : UserEntity(id, name)

@Entity
@Table(name = "weekly_menus")
class MenuEntity(
    @Id
    @Enumerated(EnumType.STRING)
    val mealTime: MealTime,

    @Column(columnDefinition = "TEXT") var monday: String = "",
    @Column(columnDefinition = "TEXT") var tuesday: String = "",
    @Column(columnDefinition = "TEXT") var wednesday: String = "",
    @Column(columnDefinition = "TEXT") var thursday: String = "",
    @Column(columnDefinition = "TEXT") var friday: String = "",
    @Column(columnDefinition = "TEXT") var saturday: String = "",
    @Column(columnDefinition = "TEXT") var sunday: String = ""
)

@Entity
@Table(name = "menu_tokens")
class MenuTokenEntity(
    @Id
    val tokenKey: String,

    val displayName: String,
)

enum class MealTime { BREAKFAST, LUNCH, DINNER }