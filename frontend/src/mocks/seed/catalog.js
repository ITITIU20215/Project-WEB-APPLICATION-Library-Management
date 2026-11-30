import { addDays } from '../clock.js'

export const CATEGORIES = [
  ['Công nghệ thông tin', 'Lập trình, cơ sở dữ liệu, mạng và hệ thống'],
  ['Toán học', 'Giải tích, đại số, xác suất và toán rời rạc'],
  ['Kinh tế', 'Kinh tế học, quản trị, tài chính và marketing'],
  ['Vật lý', 'Vật lý đại cương và vật lý hiện đại'],
  ['Sinh học', 'Sinh học đại cương, di truyền và hóa sinh'],
]

const PUBLISHERS = [
  'NXB Đại học Quốc gia TP.HCM',
  'NXB Giáo dục Việt Nam',
  'NXB Khoa học và Kỹ thuật',
  'Pearson',
  'MIT Press',
  'Prentice Hall',
  'Wiley',
  'Springer',
  'Addison-Wesley',
  'Cambridge University Press',
  'McGraw-Hill',
]

const GDVN = 'NXB Giáo dục Việt Nam'
const DHQG = 'NXB Đại học Quốc gia TP.HCM'
const KHKT = 'NXB Khoa học và Kỹ thuật'
const CUP = 'Cambridge University Press'

// [title, authors, category index, language, year, publisher, copies, fixture?]
// A fixture lists barcodes that come first (the rest are generated), plus an
// optional shelf location and ISBN.
/* prettier-ignore */
const BOOKS = [
  ['Introduction to Algorithms (4th ed.)', ['Thomas H. Cormen', 'Charles E. Leiserson', 'Ronald L. Rivest'], 0, 'en', 2022, 'MIT Press', 4, { barcodes: ['IU-000402'] }],
  ['Clean Code', ['Robert C. Martin'], 0, 'en', 2008, 'Prentice Hall', 2, { barcodes: ['IU-004512'], isbn: '9780132350884' }],
  ['Clean Architecture', ['Robert C. Martin'], 0, 'en', 2017, 'Pearson', 3],
  ['Data Structures and Algorithms in Java', ['Michael T. Goodrich', 'Roberto Tamassia'], 0, 'en', 2014, 'Wiley', 2, { barcodes: ['IU-003388'] }],
  ['Design Patterns', ['Erich Gamma', 'Richard Helm', 'Ralph Johnson'], 0, 'en', 1994, 'Addison-Wesley', 3],
  ['The Pragmatic Programmer', ['Andrew Hunt', 'David Thomas'], 0, 'en', 2019, 'Addison-Wesley', 2],
  ['Operating System Concepts', ['Abraham Silberschatz', 'Peter B. Galvin'], 0, 'en', 2018, 'Wiley', 3],
  ['Computer Networking: A Top-Down Approach', ['James F. Kurose', 'Keith W. Ross'], 0, 'en', 2021, 'Pearson', 3],
  ['Database System Concepts', ['Abraham Silberschatz', 'Henry F. Korth'], 0, 'en', 2019, 'McGraw-Hill', 3],
  ['Giáo trình Lập trình hướng đối tượng', ['Nguyễn Thanh Bình'], 0, 'vi', 2020, DHQG, 3],
  ['Giáo trình Cấu trúc dữ liệu và giải thuật', ['Đỗ Xuân Lôi'], 0, 'vi', 2019, KHKT, 3],
  ['Nhập môn Trí tuệ nhân tạo', ['Nguyễn Thanh Thủy'], 0, 'vi', 2018, KHKT, 2],
  ['Artificial Intelligence: A Modern Approach', ['Stuart Russell', 'Peter Norvig'], 0, 'en', 2020, 'Pearson', 2],

  ['Giáo trình Giải tích 1', ['Nguyễn Đình Trí'], 1, 'vi', 2017, GDVN, 2, { barcodes: ['IU-001207'] }],
  ['Giáo trình Giải tích 2', ['Nguyễn Đình Trí'], 1, 'vi', 2017, GDVN, 2],
  ['Giáo trình Đại số tuyến tính', ['Nguyễn Hữu Việt Hưng'], 1, 'vi', 2016, DHQG, 3],
  ['Xác suất thống kê', ['Đào Hữu Hồ'], 1, 'vi', 2015, DHQG, 3],
  ['Toán rời rạc', ['Nguyễn Hữu Anh'], 1, 'vi', 2014, GDVN, 2],
  ['Calculus: Early Transcendentals', ['James Stewart'], 1, 'en', 2015, CUP, 3],
  ['Linear Algebra and Its Applications', ['David C. Lay'], 1, 'en', 2016, 'Pearson', 2],
  ['Discrete Mathematics and Its Applications', ['Kenneth H. Rosen'], 1, 'en', 2018, 'McGraw-Hill', 3],
  ['Introduction to Probability', ['Joseph K. Blitzstein', 'Jessica Hwang'], 1, 'en', 2019, 'Springer', 2],
  ["Thomas' Calculus", ['George B. Thomas Jr.'], 1, 'en', 2018, 'Pearson', 2],
  ['Differential Equations', ['Dennis G. Zill'], 1, 'en', 2016, 'Wiley', 2],
  ['Phương trình vi phân', ['Nguyễn Thế Hoàn'], 1, 'vi', 2013, GDVN, 2],

  ['Kinh tế học vi mô', ['Phạm Văn Minh'], 2, 'vi', 2018, DHQG, 3],
  ['Principles of Economics', ['N. Gregory Mankiw'], 2, 'en', 2020, CUP, 3],
  ['Macroeconomics', ['Olivier Blanchard'], 2, 'en', 2017, 'Pearson', 2],
  ['Nguyên lý Marketing', ['Philip Kotler'], 2, 'vi', 2019, DHQG, 3],
  ['Marketing Management', ['Philip Kotler', 'Kevin Lane Keller'], 2, 'en', 2016, 'Pearson', 2],
  ['Corporate Finance', ['Stephen A. Ross', 'Randolph W. Westerfield'], 2, 'en', 2019, 'McGraw-Hill', 2],
  ['Quản trị học', ['Nguyễn Hải Sản'], 2, 'vi', 2016, DHQG, 3],
  ['Nguyên lý kế toán', ['Võ Văn Nhị'], 2, 'vi', 2017, GDVN, 3],
  ['Thinking, Fast and Slow', ['Daniel Kahneman'], 2, 'en', 2011, 'Springer', 2],
  ['The Wealth of Nations', ['Adam Smith'], 2, 'en', 2003, CUP, 2],
  ['Kinh tế lượng', ['Nguyễn Quang Dong'], 2, 'vi', 2012, KHKT, 2],
  ['Investments', ['Zvi Bodie', 'Alex Kane'], 2, 'en', 2018, 'McGraw-Hill', 2],

  ['Giáo trình Vật lý đại cương A1', ['Lương Duyên Bình'], 3, 'vi', 2016, GDVN, 3, { barcodes: ['IU-002931'], location: 'B2-14' }],
  ['Giáo trình Vật lý đại cương A2', ['Lương Duyên Bình'], 3, 'vi', 2016, GDVN, 3],
  ['Giáo trình Vật lý đại cương A3', ['Lương Duyên Bình'], 3, 'vi', 2016, GDVN, 2],
  ['University Physics', ['Hugh D. Young', 'Roger A. Freedman'], 3, 'en', 2019, 'Pearson', 3],
  ['Fundamentals of Physics', ['David Halliday', 'Robert Resnick', 'Jearl Walker'], 3, 'en', 2018, 'Wiley', 3],
  ['Physics for Scientists and Engineers', ['Raymond A. Serway', 'John W. Jewett'], 3, 'en', 2018, CUP, 2],
  ['Introduction to Quantum Mechanics', ['David J. Griffiths'], 3, 'en', 2018, CUP, 2],
  ['Introduction to Electrodynamics', ['David J. Griffiths'], 3, 'en', 2017, CUP, 2],
  ['A Brief History of Time', ['Stephen Hawking'], 3, 'en', 1998, 'Springer', 2],
  ['Cơ học lượng tử', ['Phạm Quý Tư'], 3, 'vi', 2014, GDVN, 2],
  ['Nhiệt động lực học và vật lý thống kê', ['Vũ Thanh Khiết'], 3, 'vi', 2012, GDVN, 2],
  ['The Feynman Lectures on Physics, Vol. 1', ['Richard P. Feynman'], 3, 'en', 2011, 'Addison-Wesley', 2],

  ['Campbell Biology', ['Lisa A. Urry', 'Michael L. Cain'], 4, 'en', 2020, 'Pearson', 3],
  ['Molecular Biology of the Cell', ['Bruce Alberts'], 4, 'en', 2014, 'Springer', 2],
  ['Sinh học đại cương', ['Trần Văn Thọ'], 4, 'vi', 2015, DHQG, 3],
  ['Sinh học phân tử', ['Phạm Thành Hổ'], 4, 'vi', 2014, GDVN, 2],
  ['Di truyền học', ['Phạm Thành Hổ'], 4, 'vi', 2013, GDVN, 3],
  ['Biochemistry', ['Jeremy M. Berg', 'Lubert Stryer'], 4, 'en', 2019, 'Wiley', 2],
  ['Lehninger Principles of Biochemistry', ['David L. Nelson', 'Michael M. Cox'], 4, 'en', 2017, 'McGraw-Hill', 2],
  ['Microbiology: An Introduction', ['Gerard J. Tortora'], 4, 'en', 2018, 'Pearson', 2],
  ['Genetics: From Genes to Genomes', ['Leland H. Hartwell'], 4, 'en', 2018, 'McGraw-Hill', 2],
  ['The Selfish Gene', ['Richard Dawkins'], 4, 'en', 2016, CUP, 2],
  ['Vi sinh vật học', ['Nguyễn Lân Dũng'], 4, 'vi', 2012, GDVN, 2],
  ['Sinh học tế bào', ['Nguyễn Như Hiền'], 4, 'vi', 2013, KHKT, 2],
]

const SHELF = ['A', 'B1', 'C', 'B2', 'D']
const DESCRIPTION = {
  vi: (title, cat) =>
    `${title} là tài liệu học tập và tham khảo thuộc lĩnh vực ${cat}, phù hợp với sinh viên đại học.`,
  en: (title, cat) =>
    `${title} is a core textbook and reference in ${cat}, suited to university students.`,
}

function isbn13(index) {
  const body = '97860' + String(1000000 + index * 7919).slice(0, 7)
  const sum = [...body].reduce((s, d, i) => s + Number(d) * (i % 2 ? 3 : 1), 0)
  return body + ((10 - (sum % 10)) % 10)
}

export function buildCatalog(rand, createdAt) {
  const categories = CATEGORIES.map(([name, description], i) => ({
    id: i + 1,
    name,
    description,
    createdAt,
    updatedAt: createdAt,
  }))
  const publishers = PUBLISHERS.map((name, i) => ({
    id: i + 1,
    name,
    createdAt,
    updatedAt: createdAt,
  }))
  const authors = []
  const authorId = (name) => {
    let author = authors.find((a) => a.name === name)
    if (!author) {
      author = {
        id: authors.length + 1,
        name,
        bio: null,
        createdAt,
        updatedAt: createdAt,
      }
      authors.push(author)
    }
    return author.id
  }

  const books = []
  const copies = []
  let barcodeSeq = 10001
  BOOKS.forEach(
    ([title, names, cat, language, year, publisher, count, fx], i) => {
      const bookCreated = `${addDays('2026-05-01', i * 3)}T03:00:00.000Z`
      const book = {
        id: i + 1,
        isbn: fx?.isbn ?? isbn13(i + 1),
        title,
        subtitle: null,
        publisherId: publishers.find((p) => p.name === publisher).id,
        publicationYear: year,
        language,
        pages: 180 + Math.floor(rand() * 700),
        description: DESCRIPTION[language](title, CATEGORIES[cat][0]),
        coverUrl: null,
        authorIds: names.map(authorId),
        categoryIds: [cat + 1],
        createdAt: bookCreated,
        updatedAt: bookCreated,
      }
      books.push(book)
      const location = fx?.location ?? `${SHELF[cat]}-${10 + ((i * 7) % 30)}`
      for (let c = 0; c < count; c++) {
        const barcode =
          fx?.barcodes?.[c] ?? `IU-${String(barcodeSeq++).padStart(6, '0')}`
        let status = 'AVAILABLE'
        if (!fx && c > 0) {
          const roll = rand()
          if (roll < 0.04) status = 'DAMAGED'
          else if (roll < 0.06) status = 'WITHDRAWN'
          else if (roll < 0.07) status = 'LOST'
        }
        copies.push({
          id: copies.length + 1,
          bookId: book.id,
          barcode,
          status,
          location,
          acquiredAt: addDays('2024-01-01', Math.floor(rand() * 700)),
          createdAt,
          updatedAt: createdAt,
        })
      }
    },
  )
  return { categories, publishers, authors, books, copies }
}
