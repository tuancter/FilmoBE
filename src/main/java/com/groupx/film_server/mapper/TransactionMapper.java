package com.groupx.film_server.mapper;

import com.groupx.film_server.dto.response.TransactionResponse;
import com.groupx.film_server.entity.Transaction;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TransactionMapper {
    TransactionResponse toResponse(Transaction transaction);
}
