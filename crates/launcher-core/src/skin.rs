// SPDX-License-Identifier: GPL-3.0-only
//! Pictures of a player: the face of a skin, the whole body and the capes.

use std::io::Cursor;

use base64::{Engine, prelude::BASE64_STANDARD};

use crate::error::{Error, Result};

type Pixel = [u8; 4];

/// An image of the game, which are all 64 pixels wide.
struct Sheet {
    pixels: Vec<u8>,
    height: usize,
}

impl Sheet {
    fn read(image: &[u8]) -> Result<Self> {
        let broken = Error::format::<png::DecodingError>;
        let mut decoder = png::Decoder::new(Cursor::new(image));
        decoder.set_transformations(
            png::Transformations::normalize_to_color8() | png::Transformations::ALPHA,
        );
        let mut reader = decoder.read_info().map_err(broken("skin"))?;
        let size = reader.output_buffer_size().filter(|size| *size <= 1 << 20);
        let mut pixels = vec![0; size.ok_or_else(|| Error::Corrupt("skin size".into()))?];
        let info = reader.next_frame(&mut pixels).map_err(broken("skin"))?;
        let height = match info.height {
            32 => 32,
            64 => 64,
            _ => 0,
        };
        if info.width != 64 || height == 0 || info.color_type != png::ColorType::Rgba {
            return Err(Error::Corrupt("this is not a skin".into()));
        }
        Ok(Self { pixels, height })
    }

    /// Outside of the image there is nothing to see.
    fn at(&self, x: usize, y: usize) -> Pixel {
        let bytes = self.pixels.get((y * 64 + x) * 4..);
        bytes
            .and_then(|bytes| bytes.first_chunk().copied())
            .unwrap_or_default()
    }

    /// Whether the arms are 3 pixels wide and not 4. The fourth column has nothing then.
    fn slim(&self) -> bool {
        self.height == 64 && (20..32).all(|y| self.at(54, y)[3] == 0)
    }
}

fn over(below: Pixel, above: Pixel) -> Pixel {
    let [r, g, b, a] = below;
    let [top_r, top_g, top_b, top] = above;
    let mix = |below: u8, above: u8| {
        let (below, above, top) = (u32::from(below), u32::from(above), u32::from(top));
        u8::try_from((below * (255 - top) + above * top) / 255).unwrap_or(255)
    };
    [mix(r, top_r), mix(g, top_g), mix(b, top_b), a.max(top)]
}

/// Returns a picture as an address (`data:`).
fn picture(width: usize, height: usize, pixel: impl Fn(usize, usize) -> Pixel) -> Result<String> {
    let pixels: Vec<u8> = (0..height)
        .flat_map(|y| (0..width).map(move |x| (x, y)))
        .flat_map(|(x, y)| pixel(x, y))
        .collect();
    let size = |side: usize| u32::try_from(side).map_err(Error::format("picture"));
    let mut image = Vec::new();
    let mut encoder = png::Encoder::new(&mut image, size(width)?, size(height)?);
    encoder.set_color(png::ColorType::Rgba);
    let wrote = encoder.write_header().and_then(|mut writer| {
        writer.write_image_data(&pixels)?;
        writer.finish()
    });
    wrote.map_err(Error::format("skin"))?;
    Ok(format!(
        "data:image/png;base64,{}",
        BASE64_STANDARD.encode(image)
    ))
}

/// Cuts the face out of a skin, of 8 × 8 pixels. Hats and hair are a second layer, 32 pixels to the right.
pub fn face(skin: &[u8]) -> Result<String> {
    let skin = Sheet::read(skin)?;
    picture(8, 8, |x, y| {
        over(skin.at(x + 8, y + 8), skin.at(x + 40, y + 8))
    })
}

/// What is seen of a cape from behind, of 10 × 16 pixels.
pub fn cape(cape: &[u8]) -> Result<String> {
    let cape = Sheet::read(cape)?;
    picture(10, 16, |x, y| cape.at(x + 1, y + 1))
}

/// A part of the body: where it goes, its size, and where its two layers are in the skin.
struct Part {
    to: (usize, usize),
    size: (usize, usize),
    from: (usize, usize),
    above: Option<(usize, usize)>,
    /// Old skins only have the limbs of one side.
    mirrored: bool,
}

/// The body from the front and from behind, of 16 × 32 pixels each.
pub struct Body {
    pub front: String,
    pub back: String,
    pub slim: bool,
}

/// `slim` is only looked for in the skin itself if nobody knows.
pub fn body(skin: &[u8], slim: Option<bool>) -> Result<Body> {
    let skin = Sheet::read(skin)?;
    let slim = slim.unwrap_or_else(|| skin.slim());
    let arm = if slim { 3 } else { 4 };
    let new = skin.height == 64;
    let side = |back: bool| {
        let part = |to, size, from, above| Part {
            to,
            size,
            from,
            above,
            mirrored: false,
        };
        let second = |place| new.then_some(place);
        // From behind, the right side of the body is at the right.
        let (head, torso, arm_x, leg_x) = if back {
            (24, 32, 48 + arm, 12)
        } else {
            (8, 20, 44, 4)
        };
        let (right_arm, left_arm) = if back { (12, 4 - arm) } else { (4 - arm, 12) };
        let (right_leg, left_leg) = if back { (8, 4) } else { (4, 8) };
        let mut parts = vec![
            part((4, 0), (8, 8), (head, 8), Some((head + 32, 8))),
            part((4, 8), (8, 12), (torso, 20), second((torso, 36))),
            part((right_arm, 8), (arm, 12), (arm_x, 20), second((arm_x, 36))),
            part((right_leg, 20), (4, 12), (leg_x, 20), second((leg_x, 36))),
        ];
        if new {
            parts.push(part(
                (left_arm, 8),
                (arm, 12),
                (arm_x - 8, 52),
                Some((arm_x + 8, 52)),
            ));
            parts.push(part(
                (left_leg, 20),
                (4, 12),
                (leg_x + 16, 52),
                Some((leg_x, 52)),
            ));
        } else {
            for (to, from) in [((left_arm, 8), arm_x), ((left_leg, 20), leg_x)] {
                parts.push(Part {
                    mirrored: true,
                    ..part(to, (4, 12), (from, 20), None)
                });
            }
        }
        picture(16, 32, |x, y| {
            let found = parts.iter().find(|part| {
                (part.to.0..part.to.0 + part.size.0).contains(&x)
                    && (part.to.1..part.to.1 + part.size.1).contains(&y)
            });
            let Some(part) = found else {
                return Pixel::default();
            };
            let (mut dx, dy) = (x - part.to.0, y - part.to.1);
            if part.mirrored {
                dx = part.size.0 - 1 - dx;
            }
            let [r, g, b, _] = skin.at(part.from.0 + dx, part.from.1 + dy);
            // The game does not let the body itself have holes.
            let below = [r, g, b, 255];
            part.above
                .map_or(below, |(x, y)| over(below, skin.at(x + dx, y + dy)))
        })
    };
    Ok(Body {
        front: side(false)?,
        back: side(true)?,
        slim,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn png(width: u32, height: u32, pixels: &[u8]) -> Vec<u8> {
        let mut image = Vec::new();
        let mut encoder = png::Encoder::new(&mut image, width, height);
        encoder.set_color(png::ColorType::Rgba);
        let wrote = encoder
            .write_header()
            .and_then(|mut w| w.write_image_data(pixels));
        assert!(wrote.is_ok());
        image
    }

    #[test]
    fn puts_the_hat_over_the_face() -> Result {
        let mut skin = vec![0; 64 * 64 * 4];
        for (index, pixel) in skin.as_chunks_mut::<4>().0.iter_mut().enumerate() {
            let (x, y) = (index % 64, index / 64);
            let colour = match (x, y) {
                (8..16, 8..16) => [200, 100, 50, 255],
                (40, 8) => [1, 2, 3, 255],
                _ => continue,
            };
            *pixel = colour;
        }
        let address = face(&png(64, 64, &skin))?;
        let data = address
            .strip_prefix("data:image/png;base64,")
            .unwrap_or_default();
        let image = BASE64_STANDARD.decode(data).unwrap_or_default();
        let mut reader = png::Decoder::new(Cursor::new(image))
            .read_info()
            .map_err(Error::format("test"))?;
        let mut pixels = vec![0; 8 * 8 * 4];
        reader
            .next_frame(&mut pixels)
            .map_err(Error::format("test"))?;
        assert_eq!(
            pixels.get(..8),
            Some(&[1, 2, 3, 255, 200, 100, 50, 255][..])
        );
        Ok(())
    }

    /// Each part of the picture says in red and green where it comes from.
    fn body_of(height: usize) -> Result<[Vec<u8>; 2]> {
        let mut skin = vec![0; 64 * height * 4];
        for (index, pixel) in skin.as_chunks_mut::<4>().0.iter_mut().enumerate() {
            let (x, y) = (index % 64, index / 64);
            let place = |n: usize| u8::try_from(n).unwrap_or_default();
            // Only the first layer, and arms of three pixels.
            let second =
                (32..48).contains(&y) || x >= 32 && y < 16 || y >= 48 && !(16..48).contains(&x);
            if !second && !((54..56).contains(&x) && (20..32).contains(&y)) {
                *pixel = [place(x), place(y), 0, 255];
            }
        }
        let height = u32::try_from(height).unwrap_or_default();
        let body = body(&png(64, height, &skin), None)?;
        assert_eq!(body.slim, height == 64);
        let read = |address: &str| {
            let data = address.trim_start_matches("data:image/png;base64,");
            let image = BASE64_STANDARD.decode(data).unwrap_or_default();
            let reader = png::Decoder::new(Cursor::new(image)).read_info();
            let mut pixels = vec![0; 16 * 32 * 4];
            let read = reader.and_then(|mut reader| reader.next_frame(&mut pixels));
            read.map_err(Error::format("test")).map(|_| pixels)
        };
        Ok([read(&body.front)?, read(&body.back)?])
    }

    fn at(picture: &[u8], x: usize, y: usize) -> Option<Pixel> {
        picture.get((y * 16 + x) * 4..)?.first_chunk().copied()
    }

    #[test]
    fn puts_the_body_together() -> Result {
        let [front, back] = body_of(64)?;
        assert_eq!(at(&front, 4, 0), Some([8, 8, 0, 255]));
        assert_eq!(at(&front, 4, 8), Some([20, 20, 0, 255]));
        assert_eq!(at(&front, 0, 8), Some([0; 4]), "the arms are slim");
        assert_eq!(at(&front, 1, 8), Some([44, 20, 0, 255]));
        assert_eq!(at(&front, 12, 8), Some([36, 52, 0, 255]));
        assert_eq!(at(&front, 4, 20), Some([4, 20, 0, 255]));
        assert_eq!(at(&front, 8, 20), Some([20, 52, 0, 255]));
        assert_eq!(at(&back, 4, 0), Some([24, 8, 0, 255]));
        assert_eq!(at(&back, 4, 8), Some([32, 20, 0, 255]));
        assert_eq!(at(&back, 12, 8), Some([51, 20, 0, 255]));
        assert_eq!(at(&back, 1, 8), Some([43, 52, 0, 255]));
        assert_eq!(at(&back, 8, 20), Some([12, 20, 0, 255]));
        assert_eq!(at(&back, 4, 20), Some([28, 52, 0, 255]));
        Ok(())
    }

    #[test]
    fn old_skins_have_the_same_limbs_at_both_sides() -> Result {
        let [front, _] = body_of(32)?;
        assert_eq!(at(&front, 0, 8), Some([44, 20, 0, 255]));
        assert_eq!(at(&front, 15, 8), Some([44, 20, 0, 255]));
        assert_eq!(at(&front, 11, 20), Some([4, 20, 0, 255]));
        Ok(())
    }

    #[test]
    fn other_images_are_refused() {
        assert!(face(b"nope").is_err());
        assert!(face(&png(8, 8, &[0; 8 * 8 * 4])).is_err());
        assert!(face(&png(64, 4, &[0; 64 * 4 * 4])).is_err());
    }
}
