package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.ActorRequest;
import com.groupx.film_server.dto.response.ActorResponse;
import com.groupx.film_server.dto.response.PagedResponse;
import com.groupx.film_server.entity.Actor;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.ActorMapper;
import com.groupx.film_server.repository.ActorRepository;
import com.groupx.film_server.repository.FilmRepository;
import com.groupx.film_server.service.ActorService;
import com.groupx.film_server.util.file.FileUtil;
import com.groupx.film_server.util.file.PathUtils;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

/**
 * ActorServiceImpl - xử lý nghiệp vụ diễn viên
 *
 * Sections:
 *  - CRUD
 *  - SEARCH
 */
@Service
public class ActorServiceImpl implements ActorService {

    private final ActorRepository actorRepository;
    private final ActorMapper actorMapper;
    private final PathUtils pathUtils;
    private final FilmRepository filmRepository;

    public ActorServiceImpl(ActorRepository actorRepository,
                            ActorMapper actorMapper,
                            PathUtils pathUtils,
                            FilmRepository filmRepository) {
        this.actorRepository = actorRepository;
        this.actorMapper = actorMapper;
        this.pathUtils = pathUtils;
        this.filmRepository = filmRepository;
    }


    // ===== CRUD =====
    @Override
    public ActorResponse create(ActorRequest req) {
        Actor a = Actor.builder()
                .name(req.getName())
                .avatarURL(req.getAvatarURL())
                .bio(req.getBio())
                .birthday(req.getBirthday())
                .nationality(req.getNationality())
                .sex(req.getSex())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        actorRepository.save(a);
        return actorMapper.toResponse(a);
    }

    @Override
    public ActorResponse update(UUID id, ActorRequest req) {
        Actor a = actorRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Diễn viên không tồn tại"));

        if (req.getName() != null) a.setName(req.getName());
        if (req.getAvatarURL() != null) a.setAvatarURL(req.getAvatarURL());
        if (req.getBio() != null) a.setBio(req.getBio());
        if (req.getBirthday() != null) a.setBirthday(req.getBirthday());
        if (req.getNationality() != null) a.setNationality(req.getNationality());
        if (req.getSex() != null) a.setSex(req.getSex());

        a.setUpdatedAt(Instant.now());
        actorRepository.save(a);
        return actorMapper.toResponse(a);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Actor a = actorRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Diễn viên không tồn tại"));

        // Remove actor khỏi film
        filmRepository.findAll().forEach(f -> {
            if (f.getActors().removeIf(ac -> ac.getId().equals(id))) {
                f.setUpdatedAt(Instant.now());
                filmRepository.save(f);
            }
        });

        // Xóa avatar nếu có
        if (a.getAvatarURL() != null && !a.getAvatarURL().isBlank()) {
            try {
                String filename = a.getAvatarURL().substring(a.getAvatarURL().lastIndexOf('/') + 1);
                Path avatarPath = pathUtils.avatarActorPath().resolve(filename);
                FileUtil.deleteFile(avatarPath.toString());
            } catch (Exception e) {
                throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể xóa avatar diễn viên", e);
            }
        }

        actorRepository.delete(a);
    }


    // ===== GET & SEARCH =====
    @Override
    public ActorResponse getById(UUID id) {
        Actor a = actorRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Diễn viên không tồn tại"));
        return actorMapper.toResponse(a);
    }

    @Override
    public PagedResponse<ActorResponse> getAll(String keyword, Pageable pageable) {
        Specification<Actor> spec = (root, query, cb) -> cb.conjunction();
        if (keyword != null && !keyword.isBlank()) {
            String likePattern = "%" + keyword.toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("name")), likePattern));
        }

        Page<Actor> page = actorRepository.findAll(spec, pageable);
        PagedResponse<ActorResponse> res = new PagedResponse<>();
        res.setContent(page.map(actorMapper::toResponse).getContent());
        res.setTotalElements(page.getTotalElements());
        res.setTotalPages(page.getTotalPages());
        res.setPage(page.getNumber());
        res.setSize(page.getSize());
        res.setLast(page.isLast());
        return res;
    }
}
