package com.nourish.meal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;

class MenuItemRoutesTest extends ApiTest {

    @Test
    void theWholeMenu() throws Exception {
        check(9, get("/api/menu-items")); // 09-menu-items-all.json
    }

    // With a resident, every item also says safe, warning or block, and why.
    @Test
    void menuWithSafetyForEachResident() throws Exception {
        check(10, get("/api/menu-items?resident_id=1")); // low sodium
        check(11, get("/api/menu-items?resident_id=2")); // fish allergy, soft texture, dislikes lemons
        check(12, get("/api/menu-items?resident_id=3")); // pureed texture
    }

    // Python looked the resident up and, if there was none, quietly returned the plain menu.
    @Test
    void anUnknownResidentGetsThePlainMenu() throws Exception {
        var plain = mvc.perform(get("/api/menu-items")).andReturn().getResponse().getContentAsString();
        var unknown = mvc.perform(get("/api/menu-items?resident_id=999999")).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(unknown).isEqualTo(plain);
    }
}
