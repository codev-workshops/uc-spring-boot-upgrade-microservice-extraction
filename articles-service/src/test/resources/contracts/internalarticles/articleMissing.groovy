import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "a missing article is reported as exists=false so comment creation returns 404"
    request {
        method GET()
        urlPath("/internal/v1/articles/exists") {
            queryParameters {
                parameter "slug": "missing"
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
        body(exists: false)
    }
}
