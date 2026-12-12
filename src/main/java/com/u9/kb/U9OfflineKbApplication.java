package com.u9.kb;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.u9.kb.**.mapper")
public class U9OfflineKbApplication {

    public static void main(String[] args) {
        SpringApplication.run(U9OfflineKbApplication.class, args);
    }

}
