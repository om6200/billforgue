package com.omp.billforgue;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.omp.billforgue.Common.ResourceNotFoundException;

@RestController 
@RequestMapping("/api/v1")
public class HelloController {

    @GetMapping("hello")
public String greeting(){
    return "Hello";
}
@GetMapping("/error-test")
public String errorTest() {
    throw ResourceNotFoundException.of("Tenant", 42);
}

}
