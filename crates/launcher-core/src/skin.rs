// SPDX-License-Identifier: GPL-3.0-only
//! The face of a player's skin.

use std::io::Cursor;

use base64::{Engine, prelude::BASE64_STANDARD};

use crate::error::{Error, Result};

/// Cuts the face out of a skin and returns it as an image address (`data:`) of 8 × 8 pixels.
pub fn face(skin: &[u8]) -> Result<String> {
    let broken = Error::format::<png::DecodingError>;
    let mut decoder = png::Decoder::new(Cursor::new(skin));
    decoder.set_transformations(
        png::Transformations::normalize_to_color8() | png::Transformations::ALPHA,
    );
    let mut reader = decoder.read_info().map_err(broken("skin"))?;
    let size = reader.output_buffer_size().filter(|size| *size <= 1 << 20);
    let mut pixels = vec![0; size.ok_or_else(|| Error::Corrupt("skin size".into()))?];
    let info = reader.next_frame(&mut pixels).map_err(broken("skin"))?;
    if info.width != 64 || info.color_type != png::ColorType::Rgba {
        return Err(Error::Corrupt("this is not a skin".into()));
    }
    let pixel = |x: usize, y: usize| {
        let bytes = pixels.get((y * 64 + x) * 4..)?;
        bytes.first_chunk::<4>().copied()
    };

    let mut face = Vec::with_capacity(8 * 8 * 3);
    for y in 8..16 {
        for x in 8..16 {
            let missing = || Error::Corrupt("this is not a skin".into());
            let [r, g, b, _] = pixel(x, y).ok_or_else(missing)?;
            // Hats and hair are a second layer, 32 pixels to the right.
            let [hat_r, hat_g, hat_b, hat] = pixel(x + 32, y).ok_or_else(missing)?;
            let mix = |below: u8, above: u8| {
                let (below, above, hat) = (u32::from(below), u32::from(above), u32::from(hat));
                u8::try_from((below * (255 - hat) + above * hat) / 255).unwrap_or(255)
            };
            face.extend([mix(r, hat_r), mix(g, hat_g), mix(b, hat_b)]);
        }
    }

    let mut image = Vec::new();
    let mut encoder = png::Encoder::new(&mut image, 8, 8);
    encoder.set_color(png::ColorType::Rgb);
    let wrote = encoder.write_header().and_then(|mut writer| {
        writer.write_image_data(&face)?;
        writer.finish()
    });
    wrote.map_err(Error::format("skin"))?;
    Ok(format!(
        "data:image/png;base64,{}",
        BASE64_STANDARD.encode(image)
    ))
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
        let mut pixels = vec![0; 8 * 8 * 3];
        reader
            .next_frame(&mut pixels)
            .map_err(Error::format("test"))?;
        assert_eq!(pixels.get(..6), Some(&[1, 2, 3, 200, 100, 50][..]));
        Ok(())
    }

    #[test]
    fn other_images_are_refused() {
        assert!(face(b"nope").is_err());
        assert!(face(&png(8, 8, &[0; 8 * 8 * 4])).is_err());
        assert!(face(&png(64, 4, &[0; 64 * 4 * 4])).is_err());
    }
}
