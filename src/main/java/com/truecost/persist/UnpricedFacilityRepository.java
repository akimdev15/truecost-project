package com.truecost.persist;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UnpricedFacilityRepository {

    private final JdbcClient jdbcClient;

    public UnpricedFacilityRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<UnpricedFacilityRow> findAll() {
        return jdbcClient.sql("""
                        select code, name, operator, latitude, longitude
                        from unpriced_facility
                        order by code
                        """)
                .query(UnpricedFacilityRow.class)
                .list();
    }

    public int insert(String code, String name, String operator, double latitude, double longitude) {
        return jdbcClient.sql("""
                        insert into unpriced_facility (code, name, operator, latitude, longitude)
                        values (:code, :name, :operator, :latitude, :longitude)
                        """)
                .param("code", code)
                .param("name", name)
                .param("operator", operator)
                .param("latitude", latitude)
                .param("longitude", longitude)
                .update();
    }

    public record UnpricedFacilityRow(String code, String name, String operator, double latitude, double longitude) {
    }
}
