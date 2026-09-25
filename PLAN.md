# Localia API — Project Plan

## Purpose

Localia is a platform where businesses can create and publish digital catalogs
of products or services.

Main domain hierarchy:

User
└── Business
└── Catalog
└── Category
└── Item

A user may own multiple businesses.

---

## Stack

- Java 17+
- Spring Boot
- Spring Security
- JWT
- Google Identity Services
- Spring Data JPA / Hibernate
- PostgreSQL
- Supabase
- Flyway
- Maven
- MapStruct
- JUnit 5
- Mockito

---

## Package Structure

Main packages:

- auth
- user
- business
- catalog
- category
- item
- publiccatalog
- common

Keep the existing feature/domain-based package structure.

Do not introduce new architectural layers unless necessary.

---

## Authentication

Authentication flow:

Google Sign-In
→ backend verifies Google ID token
→ user is created/updated
→ Localia generates its own JWT
→ frontend uses Localia JWT

Spring Security is stateless.

Public endpoints include:

- /api/auth/**
- /api/public/**
- Swagger/OpenAPI endpoints

Administration endpoints require authentication.

Angular route guards are only UX protection.
Spring Security is the real authorization layer.

---

## Authorization and Ownership

Never accept ownerId from the frontend.

The authenticated principal determines the current user.

Ownership hierarchy:

User
→ Business
→ Catalog
→ Category
→ Item

When accessing nested resources, validate the complete hierarchy.

Reuse existing ownership validation whenever possible.

For resources not owned by the authenticated user, follow the existing
not-found/security behavior used by the project.

Do not duplicate ownership logic unnecessarily.

---

## Business

A User can own multiple Businesses.

Important Business fields include:

- id
- name
- slug
- description
- businessType
- phone
- whatsapp
- address
- primaryColor
- secondaryColor
- logoUrl
- active
- published
- publishedAt

Business slug must be unique.

The backend generates and manages the slug.

---

## Business Publication

Publication is controlled only through the dedicated publication operation.

A Business can be published only when it has:

- active Business
- at least one active Catalog
- at least one active Category
- at least one active Item

Unpublishing clears publishedAt.

Publishing an already published Business should not unnecessarily reset
publishedAt.

Do not move publication logic into the generic Business update operation.

---

## Catalogs

A Business can contain multiple Catalogs.

Catalogs belong to exactly one Business.

Catalog administration must validate Business ownership.

---

## Categories

A Catalog can contain multiple Categories.

Categories belong to exactly one Catalog.

Authorization must validate:

User → Business → Catalog → Category

---

## Items

Items represent products or services.

Items belong to a Category.

Authorization must validate:

User → Business → Catalog → Category → Item

Important Item concepts include:

- regular price
- optional promotional price
- unit
- imageUrl
- available
- featured
- displayOrder
- active

Promotional price must be lower than the regular price when present.

An unavailable Item may remain visible publicly.

Inactive Items must not be exposed publicly.

---

## Public API

Public business root:

GET /api/public/businesses/{businessSlug}

Public catalog:

GET /api/public/businesses/{businessSlug}/catalogs/{catalogId}

Public endpoints must only expose valid public content.

Business must be active and published.

Catalog and Category must be active.

Item must be active.

available=false does NOT mean the Item should disappear.

Public APIs use DTOs.

Never expose JPA entities directly.

---

## Database

Database engine:

PostgreSQL hosted in Supabase.

Connection credentials must come from environment variables.

Never commit database passwords or secrets.

Hibernate configuration:

spring.jpa.hibernate.ddl-auto=validate

Never use ddl-auto=update for schema evolution.

Database schema changes must use Flyway.

Migration convention:

src/main/resources/db/migration/

Example:

V1__initial_schema.sql
V2__add_something.sql

Once a migration has been applied to a persistent/shared database,
do not modify it.

Create a new migration instead.

Test configuration may continue using H2 where already implemented.

---

## Image Storage

Images must NOT be stored as binary data in PostgreSQL.

Entities store only image URLs:

- Business.logoUrl
- Item.imageUrl

Storage abstraction:

ImageStorageService

Current operations:

- store(...)
- delete(...)

Image validation:

ImageFileValidator

Supported formats:

- JPEG
- PNG
- WEBP

Maximum application image size:

5 MB

Validation checks both MIME type and image file signature.

Never trust the original filename for storage.

Generate stored filenames server-side.

When replacing an image:

1. validate the new image
2. store the new image successfully
3. update the entity URL
4. delete the previous stored image

Current target storage provider:

Supabase Storage

Keep BusinessService and ItemService independent from the concrete
storage provider.

Current image model:

- one logo per Business
- one main image per Item

Do not implement image galleries unless explicitly requested.

---

## Supabase Storage

Target organization:

localia-images/
├── businesses/
│   └── {businessId}/
│       └── logo-{generated-id}.{extension}
└── items/
└── {itemId}/
└── image-{generated-id}.{extension}

Supabase secrets must remain backend-only.

Do not expose privileged Supabase credentials to Angular.

---

## API Conventions

Prefer existing DTOs.

Do not create new DTOs when an existing response/request already represents
the operation correctly.

Controllers should remain thin.

Business logic belongs in services.

Persistence belongs in repositories.

Mapping belongs in existing mapper classes.

Use appropriate HTTP status codes.

Keep error responses consistent with GlobalExceptionHandler.

---

## Testing

Use the existing testing style.

Add tests for meaningful behavior, especially:

- authorization/ownership
- validation
- business rules
- image upload
- publication rules

Do not rewrite unrelated tests.

Run relevant tests after implementation.

---

## Development Rules

Before modifying code:

1. Read this PLAN.md.
2. Inspect only the files relevant to the task.
3. Reuse existing code and patterns.

During implementation:

- Make the smallest coherent change.
- Do not perform unrelated refactoring.
- Do not rename unrelated classes/files.
- Do not create helper scripts unless explicitly requested.
- Do not modify Angular from this repository.
- Do not duplicate existing logic.
- Preserve existing API behavior unless the task explicitly changes it.
- Prefer simple solutions suitable for the current MVP.
- Keep future extensibility through existing abstractions.

Encoding:

- UTF-8 without BOM
- Never introduce U+FEFF
- Do not change the encoding of existing files

After implementation:

- compile the project
- run relevant tests
- fix compilation/test failures caused by the change