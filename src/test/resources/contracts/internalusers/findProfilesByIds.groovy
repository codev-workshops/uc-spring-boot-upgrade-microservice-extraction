import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "articles-service batch-loads author profiles, flagged for the viewer"
    request {
        method GET()
        urlPath("/internal/v1/users") {
            queryParameters {
                parameter "ids": "u1,u2"
                parameter "viewerId": "v1"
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
                users: [
                        [id: "u1", username: "jake", bio: "I work at statefarm", image: "https://i.stack.imgur.com/xHWG8.jpg", following: true],
                        [id: "u2", username: "jane", bio: "", image: "https://static.productionready.io/images/smiley-cyrus.jpg", following: false]
                ]
        )
    }
}
