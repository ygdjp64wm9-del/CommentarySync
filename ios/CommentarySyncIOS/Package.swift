// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "CommentarySyncIOS",
    platforms: [
        .iOS(.v17),
        .macOS(.v14)
    ],
    products: [
        .library(
            name: "CommentarySyncCore",
            targets: ["CommentarySyncCore"]
        )
    ],
    targets: [
        .target(
            name: "CommentarySyncCore",
            path: "Sources"
        )
    ]
)
