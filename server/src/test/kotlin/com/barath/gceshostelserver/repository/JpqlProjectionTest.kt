package com.barath.gceshostelserver.repository

import com.barath.common.dto.ManagedStudentDTO
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

@DataJpaTest
class JpqlProjectionTest {

    @Autowired
    lateinit var userRepository: UserRepository

    @Test
    fun `test projection query`() {
        val list = userRepository.findManagedStudentDTOs(null, null, null)
        println(list)
    }
}
