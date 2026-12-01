package com.vicinc.gamedaytmbackend;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AppPropertiesTests {

    @Test
    void sanitizesAllowedOriginsFromBracketsQuotesSpacesAndTrailingSlashes() {
        AppProperties props = new AppProperties();
        props.setAllowedOrigins(" [ \"https://shimmering-wisp-762a8b.netlify.app/\" , 'http://localhost:5173/' , https://gameday.netlify.app/// ] ");

        assertThat(props.getAllowedOriginList()).containsExactly(
                "https://shimmering-wisp-762a8b.netlify.app",
                "http://localhost:5173",
                "https://gameday.netlify.app"
        );
    }

    @Test
    void alwaysIncludesNetlifyOriginEvenIfAllowedOriginsOnlyContainsLocalhost() {
        AppProperties props = new AppProperties();
        props.setAllowedOrigins("http://localhost:5173");

        assertThat(props.getAllowedOriginList()).containsExactly(
                "http://localhost:5173",
                "https://shimmering-wisp-762a8b.netlify.app"
        );
    }
}
