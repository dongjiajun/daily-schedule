package com.dailyschedule;

import com.dailyschedule.domain.port.ExternalPort;
import com.dailyschedule.infrastructure.security.CurrentUserService;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 零冻结项目级 ArchUnit 守卫（不使用 {@code FreezingArchRule}）。
 */
@AnalyzeClasses(packages = "com.dailyschedule", importOptions = ImportOption.DoNotIncludeTests.class)
public class ProjectArchitectureTest {

    private static final int MAX_CALL_DEPTH = 5;

    @ArchTest
    void domainMustHaveZeroFrameworkAndUpperLayerDependencies(JavaClasses classes) {
        noClasses().that().resideInAPackage("com.dailyschedule.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..",
                "com.baomidou..",
                "io.jsonwebtoken..",
                "com.dailyschedule.api..",
                "com.dailyschedule.application..",
                "com.dailyschedule.infrastructure.."
            )
            .because("domain 包必须保持纯 Java 领域核心，禁止依赖 Spring/MyBatis/JWT 或上层包")
            .check(classes);
    }

    @ArchTest
    void applicationMustNotDependOnCurrentUserOrMappers(JavaClasses classes) {
        noClasses().that().resideInAPackage("com.dailyschedule.application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.dailyschedule.api..",
                "io.jsonwebtoken..",
                "com.dailyschedule.infrastructure.persistence.mapper.."
            )
            .orShould().dependOnClassesThat(JavaClass.Predicates.assignableTo(CurrentUserService.class))
            .because("application 层必须显式接收 userId，禁止回指 api、读取 CurrentUserService 或泄漏 JJWT/Mapper")
            .check(classes);
    }

    @ArchTest
    void transactionalMustNotInvokeExternalPort(JavaClasses classes) {
        transactionalExternalPortRule().check(classes);
    }

    static ArchRule transactionalExternalPortRule() {
        return methods()
            .that(haveTransactionalBoundary())
            .should(notReachExternalPort())
            .allowEmptyShould(true)
            .because("禁止在 @Transactional 边界内直接或间接调用标注 @ExternalPort 的外部端口");
    }

    private static DescribedPredicate<JavaMethod> haveTransactionalBoundary() {
        return new DescribedPredicate<>("be inside a @Transactional boundary") {
            @Override
            public boolean test(JavaMethod method) {
                return method.isAnnotatedWith(Transactional.class)
                    || method.getOwner().isAnnotatedWith(Transactional.class);
            }
        };
    }

    private static ArchCondition<JavaMethod> notReachExternalPort() {
        return new ArchCondition<>("not invoke @ExternalPort directly or transitively") {
            @Override
            public void check(JavaMethod entryMethod, ConditionEvents events) {
                Set<JavaMethod> visited = new HashSet<>();
                Deque<DepthNode> queue = new ArrayDeque<>();
                queue.add(new DepthNode(entryMethod, 0));
                visited.add(entryMethod);

                while (!queue.isEmpty()) {
                    DepthNode current = queue.poll();
                    if (current.depth >= MAX_CALL_DEPTH) {
                        continue;
                    }
                    for (JavaMethodCall call : current.method.getMethodCallsFromSelf()) {
                        JavaClass targetOwner = call.getTargetOwner();
                        if (isExternalPortType(targetOwner)) {
                            events.add(SimpleConditionEvent.violated(
                                entryMethod,
                                String.format("事务方法 %s 经深度 %d 调用了外部端口 %s.%s",
                                    entryMethod.getFullName(), current.depth + 1,
                                    targetOwner.getSimpleName(), call.getName())
                            ));
                            return;
                        }
                        if (targetOwner.getPackageName().startsWith("com.dailyschedule")) {
                            call.getTarget().resolveMember().ifPresent(resolved -> {
                                if (visited.add(resolved)) {
                                    queue.add(new DepthNode(resolved, current.depth + 1));
                                }
                            });
                        }
                    }
                }
            }
        };
    }

    private static final Set<String> DIRECT_HTTP_CLIENTS = Set.of(
        "org.springframework.web.client.RestClient",
        "org.springframework.web.client.RestTemplate",
        "java.net.http.HttpClient",
        "org.springframework.web.reactive.function.client.WebClient"
    );

    private static boolean isExternalPortType(JavaClass owner) {
        if (DIRECT_HTTP_CLIENTS.contains(owner.getName())) {
            return true;
        }
        if (owner.isAnnotatedWith(ExternalPort.class) || owner.isMetaAnnotatedWith(ExternalPort.class)) {
            return true;
        }
        return owner.getAllRawInterfaces().stream()
            .anyMatch(iface -> iface.isAnnotatedWith(ExternalPort.class));
    }

    private record DepthNode(JavaMethod method, int depth) {}

    // ─── 负向自测：证明事务内误调 @ExternalPort 会被明确拦截 ───

    @ExternalPort
    interface SyntheticExternalPort {
        String ping();
    }

    static class SyntheticBadTxCaller {
        private final SyntheticExternalPort port;
        SyntheticBadTxCaller(SyntheticExternalPort port) { this.port = port; }

        @Transactional
        void brokenTransactionalCall() {
            port.ping();
        }
    }

    @ArchTest
    void selfTest_detectsViolation(JavaClasses ignored) {
        JavaClasses synthetic = new ClassFileImporter()
            .importClasses(SyntheticExternalPort.class, SyntheticBadTxCaller.class);

        assertThatThrownBy(() -> transactionalExternalPortRule().check(synthetic))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("SyntheticExternalPort");
    }
}
