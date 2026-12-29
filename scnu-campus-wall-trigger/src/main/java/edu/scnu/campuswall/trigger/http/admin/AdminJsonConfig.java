package edu.scnu.campuswall.trigger.http.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import edu.scnu.campuswall.api.dto.AssistantDTO;
import edu.scnu.campuswall.api.dto.admin.AdminCategoryDTO;
import edu.scnu.campuswall.api.dto.admin.AdminFeedbackDTO;
import edu.scnu.campuswall.api.dto.admin.AdminModerationDTO;
import edu.scnu.campuswall.api.dto.admin.AuditDecisionRequestDTO;
import edu.scnu.campuswall.api.dto.admin.AuditSettingsRequestDTO;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 管理写接口和助手提问严格区分 JSON 标量类型，其他接口保留原有协议。 */
@Configuration(proxyBeanMethods = false)
public class AdminJsonConfig implements WebMvcConfigurer {
    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        for (HttpMessageConverter<?> converter : converters) {
            if (!(converter instanceof MappingJackson2HttpMessageConverter json)) {
                continue;
            }
            ObjectMapper strict = json.getObjectMapper().copy();
            strict.coercionConfigFor(LogicalType.Boolean)
                    .setCoercion(CoercionInputShape.String, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail);
            strict.coercionConfigFor(LogicalType.Integer)
                    .setCoercion(CoercionInputShape.String, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail);
            strict.coercionConfigFor(LogicalType.Textual)
                    .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
            for (Class<?> type : List.<Class<?>>of(AuditSettingsRequestDTO.class, AuditDecisionRequestDTO.class,
                    AssistantDTO.SettingsRequestDTO.class, AssistantDTO.QuestionRequestDTO.class,
                    AdminCategoryDTO.CreateRequestDTO.class, AdminCategoryDTO.UpdateRequestDTO.class,
                    AdminModerationDTO.BanRequestDTO.class, AdminModerationDTO.ReportRequestDTO.class,
                    AdminFeedbackDTO.ProcessRequestDTO.class)) {
                json.registerObjectMappersForType(type, (Map<MediaType, ObjectMapper> registrations) -> {
                    registrations.put(MediaType.APPLICATION_JSON, strict);
                    registrations.put(MediaType.valueOf("application/*+json"), strict);
                });
            }
        }
    }
}
