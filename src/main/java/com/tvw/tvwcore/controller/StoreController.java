package com.tvw.tvwcore.controller;

import com.tvw.tvwcore.service.VolatileStoreService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/store")
public class StoreController {
    private final VolatileStoreService service;
    public StoreController(VolatileStoreService service){
        this.service = service;
    }

    @PostMapping("/tvw/{key}")
    public String put(
            @PathVariable String key,
            @RequestBody String value,
            @RequestParam(required = false) Long ttl
    ) {
        service.put(key, value, ttl);
        return "OK";
    }


    @GetMapping("/{key}")
    public Object get(@PathVariable String key) {
        Object val = service.get(key);
        return val == null ? "NULL" : val;
    }

    @GetMapping("/cmd")
    public String run(@RequestParam String q) {
        return service.execute(q);
    }

    @DeleteMapping("/{key}")
    public String delete(@PathVariable String key){
        return service.delete(key) ? "DELETED" : "NOT_FOUND";
    }

}
