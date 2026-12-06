package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Representação imutável de uma turma (Course) retornada pela Google Classroom API.
 *
 * @author Equipe SincronIF
 */
public record ClassroomCourseDto(
        @JsonProperty("id") String id,
        @JsonProperty("name") String name,
        @JsonProperty("section") String section,
        @JsonProperty("description_heading") String descriptionHeading,
        @JsonProperty("room") String room,
        @JsonProperty("course_state") String courseState,
        @JsonProperty("alternate_link") String alternateLink
) {
}
