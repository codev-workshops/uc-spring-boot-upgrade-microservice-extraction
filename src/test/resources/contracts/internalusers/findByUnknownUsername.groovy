import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "unknown usernames are a 404, which articles-service maps to an empty result"
    request {
        method GET()
        url "/internal/v1/users/by-username/ghost"
        headers {
            header("X-Internal-Token", value(consumer(regex(".+")), producer("test-internal-token")))
        }
    }
    response {
        status NOT_FOUND()
    }
}
