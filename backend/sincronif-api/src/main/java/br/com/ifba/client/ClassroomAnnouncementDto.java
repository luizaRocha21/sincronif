package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Representação imutável de um aviso (Announcement) retornado pela Google Classroom API.
 *
 * @author Equipe SincronIF
 */
public record ClassroomAnnouncementDto(
        @JsonProperty("id") String id,
        @JsonProperty("course_id") String courseId,
        @JsonProperty("text") String text,
        @JsonProperty("state") String state,
        @JsonProperty("alternate_link") String alternateLink,
        @JsonProperty("creation_time") String creationTime,
        @JsonProperty("update_time") String updateTime,
        @JsonProperty("material_links") List<String> materialLinks
) {
}
