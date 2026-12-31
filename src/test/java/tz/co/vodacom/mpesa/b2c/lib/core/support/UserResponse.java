package tz.co.vodacom.mpesa.b2c.lib.core.support;

import tz.co.vodacom.mpesa.b2c.lib.core.response.BaseResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** A response DTO as an application would write it. */
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public class UserResponse extends BaseResponse {

    private String username;

    public static UserResponse of(long id) {
        return UserResponse.builder().id(id).username("user" + id).build();
    }
}
