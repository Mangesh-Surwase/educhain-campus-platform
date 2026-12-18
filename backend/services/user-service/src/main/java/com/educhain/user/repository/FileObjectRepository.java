package com.educhain.user.repository;

import com.educhain.user.entity.FileObject;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FileObjectRepository extends JpaRepository<FileObject, String> {
}
