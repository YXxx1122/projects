// src/pages/Home.jsx
import './Home.css';

export default function Home() {
  return (
    <section className="home-hero-section">
      {/* Left Content */}
      <div className="home-hero-text">
        <h1>Experience the Elegance in Garden Hotel.</h1>
        <p>
          Garden Hotel is among China's first luxury five-star hotels, offering a perfect blend of Chinese heritage and contemporary sophistication in the heart of the city. Set amidst a 21,000-square-meter garden with iconic 18-meter-high twin waterfalls, guests can explore 26 cultural and artistic venues that showcase the long history of Lingnan culture.
        </p>
        <a href="/rooms" className="home-btn-outline">Book Your Stay</a>
      </div>

      {/* Right Image */}
      <div className="home-hero-image">
        <img src="/Home.avif" alt="Garden Hotel Architecture" />
      </div>
    </section>
  );
}