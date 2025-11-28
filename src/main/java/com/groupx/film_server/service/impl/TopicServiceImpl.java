package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.TopicRequest;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.dto.response.TopicResponse;
import com.groupx.film_server.entity.Topic;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.TopicMapper;
import com.groupx.film_server.repository.FilmRepository;
import com.groupx.film_server.repository.TopicRepository;
import com.groupx.film_server.service.TopicService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class TopicServiceImpl implements TopicService {

    private final TopicRepository topicRepository;
    private final TopicMapper topicMapper;
    private final FilmRepository filmRepository;

    public TopicServiceImpl(TopicRepository topicRepository,
                            TopicMapper topicMapper,
                            FilmRepository filmRepository) {
        this.topicRepository = topicRepository;
        this.topicMapper = topicMapper;
        this.filmRepository = filmRepository;
    }


    @Override
    public TopicResponse create(TopicRequest req) {
        // Kiểm tra trùng tên chủ đề
        topicRepository.findByName(req.getName()).ifPresent(existing -> {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tên chủ đề đã tồn tại");
        });

        Topic t = Topic.builder()
                .name(req.getName())
                .description(req.getDescription())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        topicRepository.save(t);
        return topicMapper.toResponse(t);
    }


    @Override
    public TopicResponse update(UUID id, TopicRequest req) {
        Topic t = topicRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Chủ đề không tồn tại"));

        if (req.getName() != null && !req.getName().isBlank()) {
            topicRepository.findByName(req.getName()).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Tên chủ đề đã tồn tại");
                }
            });
            t.setName(req.getName());
        }

        if (req.getDescription() != null) {
            t.setDescription(req.getDescription());
        }

        t.setUpdatedAt(Instant.now());
        topicRepository.save(t);

        return topicMapper.toResponse(t);
    }


    @Override
    @Transactional
    public void delete(UUID id) {
        Topic t = topicRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Chủ đề không tồn tại"));

        filmRepository.findAll().forEach(f -> {
            if (f.getTopics().removeIf(tp -> tp.getId().equals(id))) {
                f.setUpdatedAt(Instant.now());
                filmRepository.save(f);
            }
        });

        topicRepository.delete(t);
    }


    @Override
    public TopicResponse getById(UUID id) {
        Topic t = topicRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Chủ đề không tồn tại"));
        return topicMapper.toResponse(t);
    }

    @Override
    public PagedResponse<TopicResponse> getAll(String keyword, String sortBy, String direction, Pageable pageable) {
        // Chuẩn hóa sort (mặc định theo createdAt DESC)
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortField = (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy;
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(dir, sortField));

        // Tạo spec (không dùng Specification.where() để tránh deprecated)
        Specification<Topic> spec = (root, query, cb) -> cb.conjunction();

        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern));
        }

        Page<Topic> page = topicRepository.findAll(spec, p);

        PagedResponse<TopicResponse> res = new PagedResponse<>();
        res.setContent(page.map(topicMapper::toResponse).getContent());
        res.setTotalElements(page.getTotalElements());
        res.setTotalPages(page.getTotalPages());
        res.setPage(page.getNumber());
        res.setSize(page.getSize());
        res.setLast(page.isLast());
        return res;
    }
}
