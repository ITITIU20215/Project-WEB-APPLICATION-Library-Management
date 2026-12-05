import test from 'node:test'
import assert from 'node:assert/strict'
import { mergeOptions, toBookRequest, toFormValues } from './bookForm.js'
import { isValidIsbn, normalizeIsbn } from '../../utils/isbn.js'

const DETAIL = {
  id: 3,
  isbn: '9786041234567',
  title: 'Dế Mèn phiêu lưu ký',
  subtitle: null,
  authors: [{ id: 1, name: 'Tô Hoài' }],
  categories: [
    { id: 2, name: 'Văn học' },
    { id: 5, name: 'Thiếu nhi' },
  ],
  publisher: { id: 4, name: 'NXB Kim Đồng' },
  publicationYear: 2020,
  language: 'vi',
  pages: 144,
  coverUrl: null,
  description: null,
  availableCopies: 2,
}

test('toFormValues keeps ids and turns nulls into empty inputs', () => {
  assert.deepEqual(toFormValues(DETAIL), {
    isbn: '9786041234567',
    title: 'Dế Mèn phiêu lưu ký',
    subtitle: '',
    authorIds: [1],
    categoryIds: [2, 5],
    publisherId: 4,
    publicationYear: 2020,
    language: 'vi',
    pages: 144,
    coverUrl: '',
    description: '',
  })
})

test('toFormValues on a book without a publisher', () => {
  assert.equal(toFormValues({ ...DETAIL, publisher: null }).publisherId, null)
})

test('toBookRequest trims text, sends blanks as null and cleans the ISBN', () => {
  assert.deepEqual(
    toBookRequest({
      isbn: ' 978-604-1234-56-7 ',
      title: '  Dế Mèn  ',
      subtitle: '   ',
      authorIds: [1],
      categoryIds: [2],
      publisherId: undefined,
      publicationYear: 2020,
      language: 'vi',
      pages: '',
      coverUrl: '',
      description: 'Truyện dài',
    }),
    {
      isbn: '9786041234567',
      title: 'Dế Mèn',
      subtitle: null,
      authorIds: [1],
      categoryIds: [2],
      publisherId: null,
      publicationYear: 2020,
      language: 'vi',
      pages: null,
      coverUrl: null,
      description: 'Truyện dài',
    },
  )
})

test('toBookRequest upper-cases an ISBN-10 check digit x', () => {
  assert.equal(toBookRequest({ isbn: '0-8044-2957-x' }).isbn, '080442957X')
})

test('mergeOptions keeps the first label for an id and drops duplicates', () => {
  assert.deepEqual(
    mergeOptions(
      [{ id: 1, name: 'Tô Hoài' }],
      [
        { id: 1, name: 'other' },
        { id: 7, name: 'Nam Cao' },
      ],
      null,
    ),
    [
      { value: 1, label: 'Tô Hoài' },
      { value: 7, label: 'Nam Cao' },
    ],
  )
})

test('isValidIsbn checks ISBN-10 and ISBN-13 checksums', () => {
  assert.equal(isValidIsbn('978-0-306-40615-7'), true)
  assert.equal(isValidIsbn('9780306406158'), false)
  assert.equal(isValidIsbn('080442957X'), true)
  assert.equal(isValidIsbn('0-8044-2957-x'), true)
  assert.equal(isValidIsbn('12345'), false)
  assert.equal(normalizeIsbn(' 978 0306-40615 7 '), '9780306406157')
})
