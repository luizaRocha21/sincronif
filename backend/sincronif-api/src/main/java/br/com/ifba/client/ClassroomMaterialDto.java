package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Representação imutável de um material de apoio (CourseWorkMaterial) retornado pela Google Classroom API.
 *
 * @author Equipe SincronIF
 */
public record ClassroomMaterialDto(
        @JsonProperty("id") String id,
        @JsonProperty("course_id") String courseId,
        @JsonProperty("title") String title,
        @JsonProperty("description") String description,
        @JsonProperty("state") String state,
        @JsonProperty("alternate_link") String alternateLink,
        @JsonProperty("creation_time") String creationTime,
        @JsonProperty("update_time") String updateTime,
        @JsonProperty("material_links") List<String> materialLinks
) {
}
