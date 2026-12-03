import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "the monolith validates the article (and learns its author) before commenting"
    request {
        method GET()
        urlPath("/internal/v1/articles/exists") {
            queryParameters {
                parameter "slug": "how-to-train-your-dragon"
            }
        }
        headers {
            header("X-Internal-Token", value(consumer(regex(".+")), producer("test-internal-token")))
        }
    }
    response {
        status OK()
        headers {
            contentType(applicationJson())
        }
        body(
                exists: true,
                id: $(consumer("3f2c1d9e-8b7a-4c6d-9e5f-1a2b3c4d5e6f"), producer(regex("[0-9a-f-]{36}"))),
                slug: "how-to-train-your-dragon",
                authorId: "author-1"
        )
    }
}
