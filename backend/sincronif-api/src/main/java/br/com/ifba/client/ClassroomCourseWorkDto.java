package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Representação imutável de uma atividade (CourseWork) retornada pela Google Classroom API.
 *
 * @author Equipe SincronIF
 */
public record ClassroomCourseWorkDto(
        @JsonProperty("id") String id,
        @JsonProperty("course_id") String courseId,
        @JsonProperty("title") String title,
        @JsonProperty("description") String description,
        @JsonProperty("state") String state,
        @JsonProperty("work_type") String workType,
        @JsonProperty("alternate_link") String alternateLink,
        @JsonProperty("creation_time") String creationTime,
        @JsonProperty("update_time") String updateTime,
        @JsonProperty("due_date_iso") String dueDateIso,
        @JsonProperty("material_links") List<String> materialLinks
) {
}
