import client from './client.js'

const data = (r) => r.data
const resource = (path) => ({
  list: (params) => client.get(path, { params }).then(data),
  create: (body) => client.post(path, body).then(data),
  update: (id, body) => client.put(`${path}/${id}`, body).then(data),
  remove: (id) => client.delete(`${path}/${id}`).then(data),
})

const authors = resource('/authors')
const categories = resource('/categories')
const publishers = resource('/publishers')

export const listBooks = (params) => client.get('/books', { params }).then(data)
export const getBook = (id) => client.get(`/books/${id}`).then(data)
export const createBook = (body) => client.post('/books', body).then(data)
export const updateBook = (id, body) =>
  client.put(`/books/${id}`, body).then(data)
export const deleteBook = (id) => client.delete(`/books/${id}`).then(data)

export const searchAuthors = (q) => authors.list({ q })
export const createAuthor = authors.create
export const updateAuthor = authors.update
export const deleteAuthor = authors.remove

export const listCategories = (params) => categories.list(params)
export const createCategory = categories.create
export const updateCategory = categories.update
export const deleteCategory = categories.remove

export const listPublishers = () => publishers.list()
export const createPublisher = publishers.create
export const updatePublisher = publishers.update
export const deletePublisher = publishers.remove
