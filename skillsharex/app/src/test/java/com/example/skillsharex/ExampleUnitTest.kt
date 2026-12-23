package com.example.skillsharex

import com.example.skillsharex.model.CourseDetailResponse
import com.example.skillsharex.model.MentorDetail
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun testMentorDetailParsing() {
        val json = """
        {
          "id": 1,
          "name": "Jana",
          "skill": "UI/UX Design",
          "phone": "9043045940",
          "rating": 4.5,
          "ratingCount": 120,
          "bio": "Experienced mentor in UI/UX Design with real-world teaching experience.",
          "experienceYears": 1,
          "expertiseList": ["UI/UX Design", "Graphic designer", "Android"],
          "image": "uploads/profile/Jana_1_1774849203.png",
          "status": "online"
        }
        """.trimIndent()

        val mentorDetail = Gson().fromJson(json, MentorDetail::class.java)
        assertNotNull(mentorDetail)
        assertEquals(1, mentorDetail.id)
        assertEquals("Jana", mentorDetail.name)
        assertEquals("UI/UX Design", mentorDetail.skill)
        assertEquals("9043045940", mentorDetail.phone)
        assertEquals(4.5, mentorDetail.rating ?: 0.0, 0.001)
        assertEquals(120, mentorDetail.ratingCount)
        assertEquals(1, mentorDetail.experienceYears)
        assertEquals(listOf("UI/UX Design", "Graphic designer", "Android"), mentorDetail.expertiseList)
        assertEquals("uploads/profile/Jana_1_1774849203.png", mentorDetail.image)
        assertEquals("online", mentorDetail.status)
    }

    @Test
    fun testMentorDetailWithoutSkillsOrImageParsing() {
        val json = """
        {
          "id": 16,
          "name": "saran",
          "skill": "",
          "phone": "8015800377",
          "rating": 4.0,
          "ratingCount": 100,
          "bio": "Mentor on SkillShareX ready to guide learners.",
          "experienceYears": 0,
          "expertiseList": [],
          "image": null,
          "status": "online"
        }
        """.trimIndent()

        val mentorDetail = Gson().fromJson(json, MentorDetail::class.java)
        assertNotNull(mentorDetail)
        assertEquals(16, mentorDetail.id)
        assertEquals("saran", mentorDetail.name)
        assertEquals("", mentorDetail.skill)
        assertNull(mentorDetail.image)
        assertTrue(mentorDetail.expertiseList.orEmpty().isEmpty())
        assertEquals("online", mentorDetail.status)
    }

    @Test
    fun testCourseDetailParsing() {
        val json = """
        {
          "success": true,
          "message": "Course details fetched successfully",
          "data": {
            "id": 1,
            "course_name": "UI/UX Design",
            "description": "Learn user research...",
            "cover_image": "uploads/courses/uiux.png",
            "rating": 4.3,
            "rating_count": 120,
            "status": "active",
            "mentor": {
              "id": 1,
              "name": "Jana",
              "status": "online",
              "image": "uploads/profile/Jana_1_1774849203.png",
              "skill": "UI/UX Design"
            }
          }
        }
        """.trimIndent()

        val response = Gson().fromJson(json, CourseDetailResponse::class.java)
        assertNotNull(response)
        assertTrue(response.success)
        assertEquals(1, response.data.id)
        assertEquals("UI/UX Design", response.data.course_name)
        assertEquals("Jana", response.data.mentor.name)
        assertEquals("UI/UX Design", response.data.mentor.skill)
        assertEquals("uploads/profile/Jana_1_1774849203.png", response.data.mentor.image)
        assertEquals("online", response.data.mentor.status)
    }

    @Test
    fun testChatbotResponseParsing() {
        val successJson = """
        {
          "success": true,
          "answer": "Jana and Gowtham are online mentors who teach Android.",
          "message": "OK"
        }
        """.trimIndent()

        val successResponse = Gson().fromJson(
            successJson,
            com.example.skillsharex.model.chatbot.ChatbotResponse::class.java
        )
        assertTrue(successResponse.success)
        assertEquals("Jana and Gowtham are online mentors who teach Android.", successResponse.answer)

        val errorJson = """
        {
          "success": false,
          "answer": "",
          "message": "AI assistant is not configured on the server yet."
        }
        """.trimIndent()

        val errorResponse = Gson().fromJson(
            errorJson,
            com.example.skillsharex.model.chatbot.ChatbotResponse::class.java
        )
        assertFalse(errorResponse.success)
        assertEquals("AI assistant is not configured on the server yet.", errorResponse.message)
    }
}
