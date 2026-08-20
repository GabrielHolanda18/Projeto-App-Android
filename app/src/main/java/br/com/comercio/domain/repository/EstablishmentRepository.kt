package br.com.comercio.domain.repository

interface EstablishmentRepository {

    fun read(): String?

    fun save(name: String): Result<Unit>
}