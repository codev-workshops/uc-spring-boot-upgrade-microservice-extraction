import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "articles-service resolves whom a user follows to build the feed"
    request {
        method GET()
        url "/internal/v1/users/v1/followed-users"
        headers {
            header("X-Internal-Token", value(consumer(regex(".+")), producer("test-internal-token")))
        }
    }
    response {
        status OK()
        headers {
            contentType(applicationJson())
        }
        body(userIds: ["u1", "u2"])
    }
}
