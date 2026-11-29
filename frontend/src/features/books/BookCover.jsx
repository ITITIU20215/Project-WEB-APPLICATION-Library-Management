import { coverColor, coverInitials } from './cover.js'
import './books.css'

// A cover block: the real cover when there is one, else initials on a
// category colour. Decorative; the title is always shown next to it.
export default function BookCover({ title, categoryId, coverUrl, size = 64 }) {
  const style = { width: size, height: Math.round((size * 4) / 3) }
  if (coverUrl) {
    return <img className="book-cover" src={coverUrl} alt="" style={style} />
  }
  return (
    <div
      className="book-cover"
      aria-hidden="true"
      style={{
        ...style,
        background: coverColor(categoryId),
        fontSize: Math.round(size * 0.36),
      }}
    >
      {coverInitials(title)}
    </div>
  )
}
