package io.github.belgif.rest.guide.validator.core;

import io.github.belgif.rest.guide.validator.core.model.OperationDefinition;
import io.github.belgif.rest.guide.validator.core.model.SchemaDefinition;
import io.github.belgif.rest.guide.validator.core.model.helper.MediaType;
import io.github.belgif.rest.guide.validator.core.parser.Parser;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.openapi.models.media.Schema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
class ApiFunctionsTest {

    @TempDir
    Path tempDir;

    @Test
    void testUrl() {
        var pattern = "^((https://)|/?)[-a-zA-Z0-9@:%._+~#=]{1,256}[a-zA-Z0-9()]{1,6}/[A-Za-z0-9]*(/[a-z0-9]+([A-Z]?[a-z0-9]+)*)*/v[0-9]+$";
        var url = "https://localhost:8080/REST/v1";
        assertTrue(url.matches(pattern));
        url = "/REST/contactData/v1";
        assertTrue(url.matches(pattern));
    }

    @Test
    void testUrlV3() {
        var pattern = "^((http://localhost/?)|(https://)|/?)[-a-zA-Z0-9@:%._+~#=]{1,256}[a-zA-Z0-9()]{1,6}(/[A-Za-z0-9]*)*(/[a-z0-9]+([A-Z]?[a-z0-9]+)*)*/v[0-9]+$";

        var url = "/api/v3";
        assertTrue(url.matches(pattern));
        url = "myserver/api/v3";
        assertTrue(url.matches(pattern), url);
        url = "/myserver/api/v3";
        assertTrue(url.matches(pattern), url);
        url = "https://myorg/api/v3";
        assertTrue(url.matches(pattern), url);
        url = "http://localhost/api/v3";
        assertTrue(url.matches(pattern), url);
        url = "http://myorg/api/v3";
        assertFalse(url.matches(pattern), url);
        url = "https://myorg/api";
        assertFalse(url.matches(pattern), url);
    }

    @Test
    void isLowerCamelCase() {
        assertTrue(ApiFunctions.isLowerCamelCase("creditCard"));
        assertTrue(ApiFunctions.isLowerCamelCase("creditCard1"));
        assertTrue(ApiFunctions.isLowerCamelCase("creditCardA"));
        assertTrue(ApiFunctions.isLowerCamelCase("cash"));
        assertTrue(ApiFunctions.isLowerCamelCase("cashId"));
        assertFalse(ApiFunctions.isLowerCamelCase("CreditCard"));
        assertFalse(ApiFunctions.isLowerCamelCase("CASH"));
    }

    @Test
    void isUpperKebabCase() {
        assertTrue(ApiFunctions.isUpperKebabCase("This-Is-Test"));
        assertTrue(ApiFunctions.isUpperKebabCase("This-Is-A-Test"));
        assertTrue(ApiFunctions.isUpperKebabCase("X-Is-Test"));
        assertFalse(ApiFunctions.isUpperKebabCase("X-IS-TEST"));
    }

    @Test
    void isNotInSetTest() {
        assertTrue(ApiFunctions.isNotInSet("notInThere", Set.of("ETag", "BelGov-*")));
        assertFalse(ApiFunctions.isNotInSet("In-There", Set.of("In-There", "Something Else", "BelGov-*")));
        assertTrue(ApiFunctions.isNotInSet(null, Set.of("ETag")));
        assertTrue(ApiFunctions.isNotInSet("null", null));
        assertTrue(ApiFunctions.isNotInSet(null, null));
        assertFalse(ApiFunctions.isNotInSet("BelGov-something-something", Set.of("In-There", "Something Else", "BelGov-*")));
    }

    @Test
    void isCompatibleMediaType() {
        List<MediaType> mediaTypes = new ArrayList<>();
        mediaTypes.add(new MediaType("application/json"));
        mediaTypes.add(new MediaType("multipart/*"));
        assertTrue(ApiFunctions.isMediaTypeIncluded("application/problem+json", mediaTypes));
        assertFalse(ApiFunctions.isMediaTypeIncluded("application/problem+xml", mediaTypes));
        assertTrue(ApiFunctions.isMediaTypeIncluded("multipart/form-data", mediaTypes));
    }

    @Test
    void existsPathWithPathParamAfterTest() {
        var result = parseOpenApi("isCollection.yaml");
        var defs = result.getPathDefinitions();
        var logos = defs.stream().filter(definition -> "/logos".equals(definition.getIdentifier())).findAny();
        assertTrue(logos.isPresent());
        assertTrue(ApiFunctions.existsPathWithPathParamAfter(logos.get().getIdentifier(), result));
    }

    @Test
    void findCallingOperationsTest() {
        var result = parseOpenApi("findCallingOperations.yaml");

        var innerSchema = getSchemaDefinition("MyChildObject", result);
        Set<OperationDefinition> operations = ApiFunctions.findOperationsUsingDefinition(innerSchema, false);
        assertEquals(3, operations.size());
        operations = ApiFunctions.findOperationsUsingDefinition(innerSchema, true);
        assertEquals(1, operations.size());

        var paramSchema = getSchemaDefinition("MyParamObject", result);
        operations = ApiFunctions.findOperationsUsingDefinition(paramSchema, false);
        assertEquals(1, operations.size());
        var operation = operations.iterator().next();
        assertEquals("myPath", operation.getModel().getOperationId());

        var allOfSchema = getSchemaDefinition("FirstImplementation", result);
        operations = ApiFunctions.findOperationsUsingDefinition(allOfSchema, false);
        assertEquals(1, operations.size());
        operation = operations.iterator().next();
        assertEquals("pathWithAllOf", operation.getModel().getOperationId());
    }

    @Test
    void testFindSchemaTypesCombinedAllOfOneOf() {
        var openapi = parseOpenApiFromString("""
                CombinedSchemaAllOfOneOf:
                  type: object
                  allOf:
                    - type: object
                    - properties:
                        a:
                          type: string
                  oneOf:
                    - type: object
                    - type: string
            """
        );
        var schema =  getSchemaDefinition("CombinedSchemaAllOfOneOf", openapi);
        var validationResult = ApiFunctions.findSchemaTypes(schema.getModel(), openapi);
        assertFalse(validationResult.hasConflict());
        assertEquals(1, validationResult.allowedTypes().size());
        assertTrue(validationResult.allowedTypes().contains(Schema.SchemaType.OBJECT));
    }

    @Test
    void testFindSchemaTypesCombinedSchemaAllOfAnyOf() {
        var openapi = parseOpenApiFromString("""
                CombinedSchemaAllOfAnyOf:
                  type: object
                  allOf:
                    - type: object
                  anyOf:
                    - type: object
                    - type: string
            """
        );
        var schema =  getSchemaDefinition("CombinedSchemaAllOfAnyOf", openapi);
        var validationResult = ApiFunctions.findSchemaTypes(schema.getModel(), openapi);
        assertFalse(validationResult.hasConflict());
        assertEquals(1, validationResult.allowedTypes().size());
        assertTrue(validationResult.allowedTypes().contains(Schema.SchemaType.OBJECT));
    }

    @Test
    void testFindSchemaTypesWithRefValid() { //split in test cases, with meaningful name describing the case being tested
        var openapi = parseOpenApiFromString("""
                    SchemaA:
                      allOf:
                        - $ref: "#/components/schemas/StringOrObject"
                        - type: object
                    StringOrObject:
                      oneOf:
                        - type: string
                        - type: object
                """);

        var schema = getSchemaDefinition("SchemaA", openapi);
        var validationResult = ApiFunctions.findSchemaTypes(schema.getModel(), openapi);
        assertFalse(validationResult.hasConflict());
        assertEquals(1, validationResult.allowedTypes().size());
    }

    @Test
    void testFindSchemaTypesWithRefInvalid() { //split in test cases, with meaningful name describing the case being tested
        var openapi = parseOpenApiFromString("""
                    SchemaIntegerAndRef:
                      allOf:
                        - type: integer
                        - $ref: "#/components/schemas/StringOrObject"
                    StringOrObject:
                      oneOf:
                        - type: string
                        - type: object
                """);
        var schema = getSchemaDefinition("SchemaIntegerAndRef", openapi);
        var validationResult = ApiFunctions.findSchemaTypes(schema.getModel(), openapi);
        assertTrue(validationResult.hasConflict());
        assertEquals(0, validationResult.allowedTypes().size());
    }

    @Test
    void testFindSchemaTypesInvalidReference() {
        var openapi = parseOpenApiFromString("""
                    InvalidReferencedSchema:
                        type: object
                        allOf:
                            $ref: "#/components/schemas/SchemaIntegerAndRef"
                    SchemaIntegerAndRef:
                      allOf:
                        - type: integer
                        - $ref: "#/components/schemas/StringOrObject"
                    StringOrObject:
                      oneOf:
                        - type: string
                        - type: object
        """);
        var schema = getSchemaDefinition("InvalidReferencedSchema", openapi);
        var validationResult = ApiFunctions.findSchemaTypes(schema.getModel(), openapi);
        assertFalse(validationResult.hasConflict());
        assertEquals(1, validationResult.allowedTypes().size());
    }


    @Test
    void testFindSchemaTypesInvalid() { //split in test cases, with meaningful name describing the case being testedZ
        var result = parseOpenApiFromString("""
                    RootSchema:
                      allOf:
                        - $ref: "#/components/schemas/SchemaA"
                        - $ref: "#/components/schemas/SchemaB"
                
                    SchemaA:
                      allOf:
                        - $ref: "#/components/schemas/SchemaC"
                        - type: object
                
                    SchemaB:
                      allOf:
                        - type: string
                        - $ref: "#/components/schemas/SchemaC"
                
                    SchemaC:
                      oneOf:
                        - type: string
                        - type: object
                """);

        var rootSchema = getSchemaDefinition("RootSchema", result);
        ApiFunctions.ConflictingSchemaValidation allowedSchemaTypes = assertDoesNotThrow(() -> ApiFunctions.findSchemaTypes(rootSchema.getModel(), result));
        assertTrue(allowedSchemaTypes.hasConflict());
        assertEquals(0, allowedSchemaTypes.allowedTypes().size());
    }

    @Test
    void testFindSchemaTypesWithCircularReference() {
        var result = parseOpenApiFromString("""
                    RootSchema:
                      allOf:
                        - $ref: "#/components/schemas/SchemaA"
                        - $ref: "#/components/schemas/SchemaB"
                
                    SchemaA:
                       type: object
                
                    SchemaB:
                      allOf:
                        - type: string
                        - pattern: ([A-Z])\\w+
                """);

        var rootSchema = getSchemaDefinition("RootSchema", result);
        assertTrue(ApiFunctions.findSchemaTypes(rootSchema.getModel(), result).hasConflict());
    }

    @Test
    void testFindSchemaTypesWithComplicatedAllOf() {
        var openapi = parseOpenApiFromString("""
                    AllOfComplicated: # this is valid
                       allOf:
                         - allOf:
                             - type: string
                         - oneOf:
                             - type: string  # violates sch-oneOf, but not this rule
                             - type: object
                             - description: "..." # any type
                """);

        var schema = getSchemaDefinition("AllOfComplicated", openapi);
        var validationResult = ApiFunctions.findSchemaTypes(schema.getModel(), openapi);
        assertFalse(validationResult.hasConflict());
        assertEquals(1, validationResult.allowedTypes().size());
    }

    @Test
    void inheritsFromSchemaWhenSchemaIsTarget() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                """);
        var schema = getSchemaDefinition("TestBase", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(schema, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWithoutAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Plain:
                      type: object
                      properties:
                        myProperty:
                          type: string
                """);
        var schema = getSchemaDefinition("Plain", openapi);
        assertFalse(ApiFunctions.inheritsFromSchema(schema, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughDirectAlias() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Alias:
                      $ref: '#/components/schemas/TestBase'
                """);
        var alias = getSchemaDefinition("Alias", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(alias, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughAliasToInheritingSchema() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    AliasMessage:
                      $ref: '#/components/schemas/Message'
                """);
        var alias = getSchemaDefinition("AliasMessage", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(alias, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughAliasChain() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    AliasMessage:
                      $ref: '#/components/schemas/Message'
                    AliasChain:
                      $ref: '#/components/schemas/AliasMessage'
                    Subtype:
                      allOf:
                        - $ref: '#/components/schemas/AliasChain'
                """);
        var aliasChain = getSchemaDefinition("AliasChain", openapi);
        var subtype = getSchemaDefinition("Subtype", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(aliasChain, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(subtype, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughDirectAllOfWithProperties() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                      properties:
                        myProperty:
                          type: string
                """);
        var message = getSchemaDefinition("Message", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaWhenMatchingAllOfBranch() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    ExtraSchema:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                        - $ref: '#/components/schemas/ExtraSchema'
                        - type: object
                """);
        var message = getSchemaDefinition("Message", openapi);
        var extraSchema = getSchemaDefinition("ExtraSchema", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(extraSchema, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWhenAllAllOfBranchesAreUnrelated() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Other:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/Other'
                        - type: object
                """);
        var message = getSchemaDefinition("Message", openapi);
        assertFalse(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughTransitiveAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    BaseMessage:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    ExtensionMessage:
                      allOf:
                        - $ref: '#/components/schemas/BaseMessage'
                """);
        var baseMessage = getSchemaDefinition("BaseMessage", openapi);
        var extensionMessage = getSchemaDefinition("ExtensionMessage", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(baseMessage, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(extensionMessage, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughNestedInlineAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - allOf:
                            - type: object
                            - allOf:
                                - $ref: '#/components/schemas/TestBase'
                """);
        var message = getSchemaDefinition("Message", openapi);
        var outerInlineSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/allOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var innerInlineSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/allOf/0/allOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var plainBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/allOf/0/allOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertTrue(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(outerInlineSchema, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(innerInlineSchema, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(plainBranch, "TestBase", openapi));
    }

    @Test
    void inlineAllOfSiblingDoesNotInheritFromContainingSchema() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    VeryNestedMessage:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                        - allOf:
                            - type: object
                """);
        var message = getSchemaDefinition("VeryNestedMessage", openapi);
        var inlineSibling = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/VeryNestedMessage/allOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var inlineChild = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/VeryNestedMessage/allOf/1/allOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertTrue(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(inlineSibling, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(inlineChild, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaThroughOneOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Choice:
                      oneOf:
                        - allOf:
                            - $ref: '#/components/schemas/TestBase'
                        - type: object
                """);
        var choice = getSchemaDefinition("Choice", openapi);
        var inheritingBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Choice/oneOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var plainBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Choice/oneOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(choice, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(inheritingBranch, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(plainBranch, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaThroughReferencedOneOfSubtype() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    ExtensionMessage:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    ReferencedSubtype:
                      oneOf:
                        - $ref: '#/components/schemas/ExtensionMessage'
                        - type: object
                """);
        var subtype = getSchemaDefinition("ReferencedSubtype", openapi);
        var inheritingBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/ReferencedSubtype/oneOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var plainBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/ReferencedSubtype/oneOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(subtype, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(inheritingBranch, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(plainBranch, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaThroughAnyOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Choice:
                      anyOf:
                        - allOf:
                            - $ref: '#/components/schemas/TestBase'
                        - type: object
                """);
        var choice = getSchemaDefinition("Choice", openapi);
        var inheritingBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Choice/anyOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var plainBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Choice/anyOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(choice, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(inheritingBranch, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(plainBranch, "TestBase", openapi));
    }

    @Test
    void alternativeBaseReferencesDoNotConferInheritanceOnWrappersOrSiblings() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    PlainOneOf:
                      oneOf:
                        - $ref: '#/components/schemas/TestBase'
                        - type: object
                    PlainAnyOf:
                      anyOf:
                        - $ref: '#/components/schemas/TestBase'
                        - type: object
                """);
        var plainOneOf = getSchemaDefinition("PlainOneOf", openapi);
        var oneOfReference = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/PlainOneOf/oneOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var oneOfSibling = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/PlainOneOf/oneOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var plainAnyOf = getSchemaDefinition("PlainAnyOf", openapi);
        var anyOfReference = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/PlainAnyOf/anyOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var anyOfSibling = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/PlainAnyOf/anyOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(plainOneOf, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(oneOfReference, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(oneOfSibling, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(plainAnyOf, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(anyOfReference, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(anyOfSibling, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWhenEveryOneOfBranchInherits() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    SchemaOne:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    SchemaTwo:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    OneOfSchema:
                      oneOf:
                        - $ref: '#/components/schemas/SchemaOne'
                        - $ref: '#/components/schemas/SchemaTwo'
                      discriminator:
                        propertyName: myProperty
                        mapping:
                          first: '#/components/schemas/SchemaOne'
                          second: '#/components/schemas/SchemaTwo'
                """);
        var schemaOne = getSchemaDefinition("SchemaOne", openapi);
        var schemaTwo = getSchemaDefinition("SchemaTwo", openapi);
        var oneOfSchema = getSchemaDefinition("OneOfSchema", openapi);
        var firstBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/OneOfSchema/oneOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var secondBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/OneOfSchema/oneOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertTrue(ApiFunctions.inheritsFromSchema(schemaOne, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(schemaTwo, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(oneOfSchema, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(firstBranch, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(secondBranch, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWhenEveryAnyOfBranchInherits() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    SchemaOne:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    SchemaTwo:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    AnyOfSchema:
                      anyOf:
                        - $ref: '#/components/schemas/SchemaOne'
                        - $ref: '#/components/schemas/SchemaTwo'
                """);
        var schemaOne = getSchemaDefinition("SchemaOne", openapi);
        var schemaTwo = getSchemaDefinition("SchemaTwo", openapi);
        var anyOfSchema = getSchemaDefinition("AnyOfSchema", openapi);
        var firstBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/AnyOfSchema/anyOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var secondBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/AnyOfSchema/anyOf/1".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertTrue(ApiFunctions.inheritsFromSchema(schemaOne, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(schemaTwo, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(anyOfSchema, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(firstBranch, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(secondBranch, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWhenMixedAlternativesInterruptAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    MixedComposition:
                      allOf:
                        - oneOf:
                            - anyOf:
                                - $ref: '#/components/schemas/TestBase'
                                - type: object
                            - type: object
                """);
        var mixedComposition = getSchemaDefinition("MixedComposition", openapi);
        var oneOfWrapper = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var anyOfWrapper = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0/oneOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var referenceBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0/oneOf/0/anyOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(mixedComposition, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(oneOfWrapper, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(anyOfWrapper, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(referenceBranch, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWhenOneOfInterruptsAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    MixedComposition:
                      allOf:
                        - oneOf:
                            - $ref: '#/components/schemas/TestBase'
                            - type: object
                """);
        var mixedComposition = getSchemaDefinition("MixedComposition", openapi);
        var oneOfWrapper = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var referenceBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0/oneOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(mixedComposition, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(oneOfWrapper, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(referenceBranch, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWhenAnyOfInterruptsAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    MixedComposition:
                      allOf:
                        - anyOf:
                            - $ref: '#/components/schemas/TestBase'
                            - type: object
                """);
        var mixedComposition = getSchemaDefinition("MixedComposition", openapi);
        var anyOfWrapper = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var referenceBranch = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/MixedComposition/allOf/0/anyOf/0".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(mixedComposition, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(anyOfWrapper, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(referenceBranch, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughAllOfAlongsideOneOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Combined:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                      oneOf:
                        - type: object
                        - type: string
                """);
        var combined = getSchemaDefinition("Combined", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(combined, "TestBase", openapi));
    }

    @Test
    void inheritsFromSchemaThroughAllOfAlongsideAnyOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Combined:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                      anyOf:
                        - type: object
                        - type: string
                """);
        var combined = getSchemaDefinition("Combined", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(combined, "TestBase", openapi));
    }

    @Test
    void inlinePropertyCanInheritWithoutItsContainerInheriting() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Container:
                      type: object
                      properties:
                        myProperty:
                          allOf:
                            - $ref: '#/components/schemas/TestBase'
                          properties:
                            myProperty:
                              type: string
                              nullable: true
                """);
        var container = getSchemaDefinition("Container", openapi);
        var propertySchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var nestedPropertySchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty/properties/myProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(container, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(propertySchema, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(nestedPropertySchema, "TestBase", openapi));
    }

    @Test
    void referencedPropertyDoesNotConferInheritanceOnItsContainer() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    Container:
                      type: object
                      properties:
                        myProperty:
                          $ref: '#/components/schemas/Message'
                """);
        var container = getSchemaDefinition("Container", openapi);
        var propertySchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(container, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(propertySchema, "TestBase", openapi));
    }

    @Test
    void arrayItemsCanInheritWithoutTheirArrayOrContainerInheriting() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Container:
                      type: object
                      properties:
                        myProperty:
                          type: array
                          items:
                            allOf:
                              - $ref: '#/components/schemas/TestBase'
                """);
        var container = getSchemaDefinition("Container", openapi);
        var arraySchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var itemsSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty/items".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(container, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(arraySchema, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(itemsSchema, "TestBase", openapi));
    }

    @Test
    void additionalPropertiesCanInheritWithoutTheirMapOrContainerInheriting() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Container:
                      type: object
                      properties:
                        myProperty:
                          type: object
                          additionalProperties:
                            allOf:
                              - $ref: '#/components/schemas/TestBase'
                """);
        var container = getSchemaDefinition("Container", openapi);
        var mapSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var mapValueSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Container/properties/myProperty/additionalProperties".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(container, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(mapSchema, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(mapValueSchema, "TestBase", openapi));
    }

    @Test
    void nestedSchemasDoNotInheritFromTheirEnclosingSchema() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                      properties:
                        myProperty:
                          type: object
                        myArrayProperty:
                          type: array
                          items:
                            type: object
                      additionalProperties:
                        type: object
                """);
        var message = getSchemaDefinition("Message", openapi);
        var propertySchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/properties/myProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var arraySchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/properties/myArrayProperty".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var itemsSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/properties/myArrayProperty/items".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        var mapValueSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/Message/additionalProperties".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertTrue(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(propertySchema, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(arraySchema, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(itemsSchema, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(mapValueSchema, "TestBase", openapi));
    }

    @Test
    void discriminatorMappingsDoNotEstablishInheritance() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Message:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                    MappedOnly:
                      type: object
                      discriminator:
                        propertyName: myProperty
                        mapping:
                          first: '#/components/schemas/Message'
                    ParentSchema:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                      discriminator:
                        propertyName: myProperty
                        mapping:
                          first: '#/components/schemas/Message'
                """);
        var message = getSchemaDefinition("Message", openapi);
        var mappedOnly = getSchemaDefinition("MappedOnly", openapi);
        var parentSchema = getSchemaDefinition("ParentSchema", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(message, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(mappedOnly, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(parentSchema, "TestBase", openapi));
    }

    @Test
    void inheritanceFromSchemaIsDirectional() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    ExtensionMessage:
                      allOf:
                        - $ref: '#/components/schemas/TestBase'
                """);
        var extensionMessage = getSchemaDefinition("ExtensionMessage", openapi);
        var testBase = getSchemaDefinition("TestBase", openapi);
        assertTrue(ApiFunctions.inheritsFromSchema(extensionMessage, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(testBase, "ExtensionMessage", openapi));
    }

    @Test
    void inheritsFromSchemaMatchesResolvedIdentifierNotTitleOrAliasName() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Plain:
                      title: TestBase
                      type: object
                    Alias:
                      $ref: '#/components/schemas/TestBase'
                """);
        var plain = getSchemaDefinition("Plain", openapi);
        var alias = getSchemaDefinition("Alias", openapi);
        var testBase = getSchemaDefinition("TestBase", openapi);
        assertFalse(ApiFunctions.inheritsFromSchema(plain, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(alias, "Alias", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(alias, "TestBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(testBase, "testBase", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(testBase, "Test", openapi));
        assertFalse(ApiFunctions.inheritsFromSchema(testBase, "MissingSchema", openapi));
    }

    @Test
    void doesNotInheritFromSchemaForEmptySchema() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    Empty: {}
                """);
        var schema = getSchemaDefinition("Empty", openapi);
        assertFalse(ApiFunctions.inheritsFromSchema(schema, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaForEmptyAllOf() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    EmptyAllOf:
                      type: object
                """);
        var schema = getSchemaDefinition("EmptyAllOf", openapi);
        // Exercise the empty-list boundary without parsing an invalid allOf composition.
        schema.getModel().setAllOf(List.of());
        assertFalse(ApiFunctions.inheritsFromSchema(schema, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaThroughNot() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                    NotBase:
                      not:
                        $ref: '#/components/schemas/TestBase'
                """);
        var notBase = getSchemaDefinition("NotBase", openapi);
        var referenceSchema = openapi.getSchemas().stream()
                .filter(def -> "/components/schemas/NotBase/not".equals(def.getPrintableJsonPointer()))
                .findFirst().orElseThrow();
        assertFalse(ApiFunctions.inheritsFromSchema(notBase, "TestBase", openapi));
        assertTrue(ApiFunctions.inheritsFromSchema(referenceSchema, "TestBase", openapi));
    }

    @Test
    void doesNotInheritFromSchemaWithNullTargetName() {
        var openapi = parseOpenApiFromString("""
                    TestBase:
                      type: object
                """);
        var schema = getSchemaDefinition("TestBase", openapi);
        assertFalse(ApiFunctions.inheritsFromSchema(schema, null, openapi));
    }

    private SchemaDefinition getSchemaDefinition(String schemaIdentifier, Parser.ParserResult parserResult) {
        return parserResult.getSchemas().stream()
                .filter(def -> def.getIdentifier() != null && def.getIdentifier().equals(schemaIdentifier))
                .findAny().get();
    }

    private Parser.ParserResult parseOpenApi(String fileName) {
        var oas = new ViolationReport();
        var file = new File(Objects.requireNonNull(this.getClass().getResource("../rules/" + fileName)).getFile());
        return new Parser(file).parse(oas);
    }

    private Parser.ParserResult parseOpenApiFromString(String schemasString) { //via temp file
        var openApiContents = """
                openapi: 3.0.1
                info:
                  title: TestCase
                  version: '1.0'
                servers:
                  - url: '/api/v1'
                paths: {}
                components:
                  schemas:
                """
                + schemasString;
        var oas = new ViolationReport();
        Path tempOpenApiFile = tempDir.resolve("tempOpenApiFile.yaml");
        try {
            Files.write(tempOpenApiFile, openApiContents.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return new Parser(tempOpenApiFile.toFile()).parse(oas);
    }
    @Test
    void findNonNullPropertiesTest() {
        var oas = new ViolationReport();
        var file = new File(Objects.requireNonNull(this.getClass().getResource("../rules/findCallingOperations.yaml")).getFile());
        var result = new Parser(file).parse(oas);

        var schema = result.getSchemas().stream().filter(d -> d.getPrintableJsonPointer().equals("/components/schemas/EncapsulatingSchema")).findFirst().get().getModel();
        List<String> nonNullProperties = assertDoesNotThrow(() -> ApiFunctions.findNonNullProperties(schema));
        assertNotNull(nonNullProperties);
        assertFalse(nonNullProperties.isEmpty());
        assertFalse(nonNullProperties.contains("sw"));
        assertFalse(nonNullProperties.stream().anyMatch(s -> s.startsWith("get")|| s.startsWith("is")));
    }

}