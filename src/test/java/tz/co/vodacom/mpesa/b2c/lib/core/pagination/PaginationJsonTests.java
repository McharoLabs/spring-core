package tz.co.vodacom.mpesa.b2c.lib.core.pagination;

import static org.assertj.core.api.Assertions.assertThat;

import tz.co.vodacom.mpesa.b2c.lib.core.support.UserResponse;
import tz.co.vodacom.mpesa.b2c.lib.idmask.jackson.IdMaskJacksonModule;
import tz.co.vodacom.mpesa.b2c.lib.idmask.service.HashidsIdMasker;
import tz.co.vodacom.mpesa.b2c.lib.idmask.service.IdMasker;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PaginationJsonTests {

    @Test
    void cursorsArePlainNumbersWithoutIdMasking() {
        String json = JsonMapper.builder().build().writeValueAsString(new Pagination(true, false, 42L, null));

        assertThat(json).contains("\"nextCursor\":42").contains("\"hasNext\":true");
    }

    @Test
    void cursorsAreMaskedWithSpringIdMask() {
        IdMasker masker = new HashidsIdMasker("unit-test-salt", 32, null);
        JsonMapper mapper = JsonMapper.builder().addModule(new IdMaskJacksonModule(masker)).build();

        Map<?, ?> tree = mapper.readValue(mapper.writeValueAsString(new Pagination(true, true, 42L, 7L)), Map.class);

        assertThat(tree.get("nextCursor")).isEqualTo(masker.mask(42));
        assertThat(tree.get("previousCursor")).isEqualTo(masker.mask(7));
    }

    @Test
    void responseIdIsMaskedWithSpringIdMask() {
        IdMasker masker = new HashidsIdMasker("unit-test-salt", 32, null);
        JsonMapper mapper = JsonMapper.builder().addModule(new IdMaskJacksonModule(masker)).build();

        Map<?, ?> tree = mapper.readValue(mapper.writeValueAsString(UserResponse.of(42)), Map.class);

        assertThat(tree.get("id")).isEqualTo(masker.mask(42));
    }
}
