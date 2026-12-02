package com.example.demo.repository;

import com.example.demo.model.Batch;

import java.util.Collection;

public interface BatchRepository {

    Batch save(Batch batch);

    Batch findById(Long id);

    Collection<Batch> findAll();
}
