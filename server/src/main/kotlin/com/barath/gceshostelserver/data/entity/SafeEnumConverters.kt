package com.barath.gceshostelserver.data.entity

import com.barath.common.data.AnnouncementLevel
import com.barath.common.data.ComplaintType
import com.barath.common.dto.MealTime
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter(autoApply = true)
class SafeMealTimeConverter : AttributeConverter<MealTime, String> {
    override fun convertToDatabaseColumn(attribute: MealTime): String = attribute.name
    override fun convertToEntityAttribute(dbData: String?): MealTime {
        if (dbData == null) return MealTime.BREAKFAST
        return try { MealTime.valueOf(dbData) } catch (e: IllegalArgumentException) { MealTime.BREAKFAST }
    }
}

@Converter(autoApply = true)
class SafeComplaintTypeConverter : AttributeConverter<ComplaintType, String> {
    override fun convertToDatabaseColumn(attribute: ComplaintType): String = attribute.name
    override fun convertToEntityAttribute(dbData: String?): ComplaintType {
        if (dbData == null) return ComplaintType.NONE
        return try { ComplaintType.valueOf(dbData) } catch (e: IllegalArgumentException) { ComplaintType.NONE }
    }
}

@Converter(autoApply = true)
class SafeAnnouncementLevelConverter : AttributeConverter<AnnouncementLevel, String> {
    override fun convertToDatabaseColumn(attribute: AnnouncementLevel): String = attribute.name
    override fun convertToEntityAttribute(dbData: String?): AnnouncementLevel {
        if (dbData == null) return AnnouncementLevel.NONE
        return try { AnnouncementLevel.valueOf(dbData) } catch (e: IllegalArgumentException) { AnnouncementLevel.NONE }
    }
}
