package com.mycplus.platform.product.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.yaml.JacksonYamlHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Keeps API payloads on JSON. Springdoc's generated YAML document is returned as bytes and does
 * not need the general YAML HTTP message converter that arrives with Jackson YAML support. Leaving
 * that converter registered would add YAML request and response bodies that the contract does not
 * describe.
 */
@Configuration(proxyBeanMethods = false)
class ApiMediaTypeConfiguration implements WebMvcConfigurer {

    @Override
    public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
        builder.configureMessageConvertersList(converters ->
                converters.removeIf(converter -> converter instanceof JacksonYamlHttpMessageConverter));
    }
}
