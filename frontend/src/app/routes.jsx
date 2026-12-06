import { lazy, Suspense } from 'react'
import { createBrowserRouter } from 'react-router'
import AuthLayout from '../layouts/AuthLayout.jsx'
import ProtectedRoute from '../routes/ProtectedRoute.jsx'
import { rolesFor } from '../routes/access.js'
import { PageSpinner } from './AppProviders.jsx'

const lazyPage = (load) => lazy(load)

// Lazy so the login page does not load the sidebar, header menus and drawer.
const AppLayout = lazyPage(() => import('../layouts/AppLayout.jsx'))
const NotFoundPage = lazyPage(() => import('../pages/NotFoundPage.jsx'))

const LoginPage = lazyPage(() => import('../pages/auth/LoginPage.jsx'))
const RegisterPage = lazyPage(() => import('../pages/auth/RegisterPage.jsx'))
const AccountPage = lazyPage(() => import('../pages/auth/AccountPage.jsx'))
const ChangePasswordPage = lazyPage(
  () => import('../pages/auth/ChangePasswordPage.jsx'),
)
const SearchPage = lazyPage(() => import('../pages/search/SearchPage.jsx'))
const BookDetailPage = lazyPage(
  () => import('../pages/books/BookDetailPage.jsx'),
)
const RulesPage = lazyPage(() => import('../pages/RulesPage.jsx'))
const MyLoansPage = lazyPage(() => import('../pages/my/MyLoansPage.jsx'))
const MyReservationsPage = lazyPage(
  () => import('../pages/my/MyReservationsPage.jsx'),
)
const MyFinesPage = lazyPage(() => import('../pages/my/MyFinesPage.jsx'))
const MyWishlistPage = lazyPage(() => import('../pages/my/MyWishlistPage.jsx'))
const CheckoutPage = lazyPage(() => import('../pages/desk/CheckoutPage.jsx'))
const ReturnPage = lazyPage(() => import('../pages/desk/ReturnPage.jsx'))
const CopyLookupPage = lazyPage(
  () => import('../pages/staff/CopyLookupPage.jsx'),
)
const HoldShelfPage = lazyPage(() => import('../pages/staff/HoldShelfPage.jsx'))
const LoanListPage = lazyPage(() => import('../pages/staff/LoanListPage.jsx'))
const BookFormPage = lazyPage(() => import('../pages/staff/BookFormPage.jsx'))
const CatalogPage = lazyPage(() => import('../pages/staff/CatalogPage.jsx'))
const UserListPage = lazyPage(() => import('../pages/staff/UserListPage.jsx'))
const UserDetailPage = lazyPage(
  () => import('../pages/staff/UserDetailPage.jsx'),
)
const CreateStaffPage = lazyPage(
  () => import('../pages/staff/CreateStaffPage.jsx'),
)
const FineListPage = lazyPage(() => import('../pages/staff/FineListPage.jsx'))
const AuditLogPage = lazyPage(() => import('../pages/staff/AuditLogPage.jsx'))
const DashboardPage = lazyPage(() => import('../pages/staff/DashboardPage.jsx'))
const SettingsPage = lazyPage(() => import('../pages/staff/SettingsPage.jsx'))
const OverdueReportPage = lazyPage(
  () => import('../pages/staff/reports/OverdueReportPage.jsx'),
)
const CirculationReportPage = lazyPage(
  () => import('../pages/staff/reports/CirculationReportPage.jsx'),
)
const TopBooksReportPage = lazyPage(
  () => import('../pages/staff/reports/TopBooksReportPage.jsx'),
)
const ActiveMembersReportPage = lazyPage(
  () => import('../pages/staff/reports/ActiveMembersReportPage.jsx'),
)

const page = (Page) => (
  <Suspense fallback={<PageSpinner />}>
    <Page />
  </Suspense>
)

// Role lists live only in routes/access.js (rolesFor).
const guarded = (path, Page) => ({
  path,
  element: <ProtectedRoute roles={rolesFor(path)}>{page(Page)}</ProtectedRoute>,
})
const open = (path, Page) => ({ path, element: page(Page) })

export const routes = [
  {
    element: <AuthLayout />,
    children: [open('/login', LoginPage), open('/register', RegisterPage)],
  },
  {
    element: page(AppLayout),
    children: [
      open('/', SearchPage),
      open('/search', SearchPage),
      open('/categories/:id', SearchPage),
      open('/books/:id', BookDetailPage),
      open('/rules', RulesPage),

      guarded('/account', AccountPage),
      guarded('/account/password', ChangePasswordPage),

      guarded('/my/loans', MyLoansPage),
      guarded('/my/reservations', MyReservationsPage),
      guarded('/my/fines', MyFinesPage),
      guarded('/my/wishlist', MyWishlistPage),

      guarded('/desk/checkout', CheckoutPage),
      guarded('/desk/return', ReturnPage),

      guarded('/staff', DashboardPage),
      guarded('/staff/copies/lookup', CopyLookupPage),
      guarded('/staff/reservations', HoldShelfPage),
      guarded('/staff/loans', LoanListPage),
      guarded('/staff/books/new', BookFormPage),
      guarded('/staff/books/:id/edit', BookFormPage),
      guarded('/staff/catalog/authors', CatalogPage),
      guarded('/staff/catalog/categories', CatalogPage),
      guarded('/staff/catalog/publishers', CatalogPage),
      guarded('/staff/users', UserListPage),
      guarded('/staff/users/new', CreateStaffPage),
      guarded('/staff/users/:id', UserDetailPage),
      guarded('/staff/fines', FineListPage),
      guarded('/staff/reports/overdue', OverdueReportPage),
      guarded('/staff/reports/circulation', CirculationReportPage),
      guarded('/staff/reports/top-books', TopBooksReportPage),
      guarded('/staff/reports/active-members', ActiveMembersReportPage),
      guarded('/staff/settings', SettingsPage),
      guarded('/staff/audit', AuditLogPage),

      { path: '*', element: page(NotFoundPage) },
    ],
  },
]

export const router = createBrowserRouter(routes)
