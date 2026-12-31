// Build-time rendering of the existing 30-unit WeatherScreen.Masthead leaf.
import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

let output = URL(fileURLWithPath: CommandLine.arguments[1])
let space = CGColorSpace(name: CGColorSpace.sRGB)!
let context = CGContext(data: nil, width: 1024, height: 1024, bitsPerComponent: 8,
                        bytesPerRow: 4096, space: space,
                        bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
context.setFillColor(red: 16/255, green: 48/255, blue: 66/255, alpha: 1)
context.fill(CGRect(x: 0, y: 0, width: 1024, height: 1024))
context.translateBy(x: 122, y: 902)
context.scaleBy(x: 26, y: -26)
context.move(to: CGPoint(x: 15, y: 1))
let leaf: [(CGFloat, CGFloat)] = [
    (18,7), (21,5), (20,14), (24,10), (25,13), (30,12), (28,17), (30,18),
    (22,24), (23,26), (16,25), (16,30), (14,30), (14,25), (7,26), (8,24),
    (0,18), (2,17), (0,12), (5,13), (6,10), (10,14), (9,5), (12,7)
]
for (x, y) in leaf { context.addLine(to: CGPoint(x: x, y: y)) }
context.closePath()
context.setFillColor(red: 215/255, green: 64/255, blue: 59/255, alpha: 1)
context.fillPath()
let destination = CGImageDestinationCreateWithURL(output as CFURL, UTType.png.identifier as CFString, 1, nil)!
CGImageDestinationAddImage(destination, context.makeImage()!, nil)
precondition(CGImageDestinationFinalize(destination))
