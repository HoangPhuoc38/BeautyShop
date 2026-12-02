package com.beautyshop;


import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "couchdb.url=http://127.0.0.1:5984",
        "couchdb.username=test",
        "couchdb.password=test",
        "couchdb.database=beauty_shop_test"
})
class BeautyshopBackendApplicationTests {

    @Test
    void contextLoads() {
    }

}