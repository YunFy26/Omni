.PHONY: backend frontend test build

backend:
	mvn spring-boot:run

frontend:
	cd web && npm run dev

test:
	mvn test

build:
	mvn package
	cd web && npm run build
