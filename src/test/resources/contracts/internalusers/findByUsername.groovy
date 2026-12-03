import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "articles-service resolves an author/favoritedBy username to a user id"
    request {
        method GET()
        url "/internal/v1/users/by-username/jake"
        headers {
            header("X-Internal-Token", value(consumer(regex(".+")), producer("test-internal-token")))
        }
    }
    response {
        status OK()
        headers {
            contentType(applicationJson())
        }
        body(user: [id: "u1", username: "jake", bio: "I work at statefarm", image: "https://i.stack.imgur.com/xHWG8.jpg", following: false])
    }
}
