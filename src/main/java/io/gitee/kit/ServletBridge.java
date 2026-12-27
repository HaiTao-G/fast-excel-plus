package io.gitee.kit;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Servlet API 反射桥接工具
 * <p>
 * 同时兼容 Spring Boot 2.x ({@code javax.servlet.http.*}) 与
 * Spring Boot 3.x / 4.x ({@code jakarta.servlet.http.*})，无需任何构建期或容器级字节码转换插件。
 * 优先解析 public 接口上的方法句柄，兼容 Tomcat / Undertow / Jetty 及 JDK 17+ 模块封装。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public final class ServletBridge {

    private static final ConcurrentMap<Class<?>, ResponseMethods> RESPONSE_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentMap<Class<?>, Method> REQUEST_INPUT_STREAM_CACHE = new ConcurrentHashMap<>();

    private ServletBridge() {
    }

    /**
     * 设置 HttpServletResponse 的 Content-Type（兼容 javax / jakarta）
     */
    public static void setContentType(Object response, String contentType) {
        invoke(resolveResponse(response).setContentType, response, contentType);
    }

    /**
     * 设置 HttpServletResponse 的字符编码（兼容 javax / jakarta）
     */
    public static void setCharacterEncoding(Object response, String encoding) {
        invoke(resolveResponse(response).setCharacterEncoding, response, encoding);
    }

    /**
     * 设置 HttpServletResponse 的响应头（兼容 javax / jakarta）
     */
    public static void setHeader(Object response, String name, String value) {
        invoke(resolveResponse(response).setHeader, response, name, value);
    }

    /**
     * 获取 HttpServletResponse 的字节输出流（兼容 javax / jakarta）
     */
    public static OutputStream getOutputStream(Object response) throws IOException {
        try {
            return (OutputStream) resolveResponse(response).getOutputStream.invoke(response);
        } catch (InvocationTargetException e) {
            Throwable target = e.getTargetException();
            if (target instanceof IOException) {
                throw (IOException) target;
            }
            if (target instanceof RuntimeException) {
                throw (RuntimeException) target;
            }
            throw new ExcelException("Failed to obtain response OutputStream: " + target.getMessage());
        } catch (IllegalAccessException e) {
            throw new ExcelException("Failed to access response getOutputStream: " + e.getMessage());
        }
    }

    /**
     * 获取 HttpServletRequest 的字节输入流（兼容 javax / jakarta）
     */
    public static InputStream getInputStream(Object request) throws IOException {
        if (request == null) {
            throw new IllegalArgumentException("HttpServletRequest must not be null");
        }
        Method method = REQUEST_INPUT_STREAM_CACHE.computeIfAbsent(
                request.getClass(),
                cls -> findPublicMethod(cls, "getInputStream"));
        try {
            return (InputStream) method.invoke(request);
        } catch (InvocationTargetException e) {
            Throwable target = e.getTargetException();
            if (target instanceof IOException) {
                throw (IOException) target;
            }
            if (target instanceof RuntimeException) {
                throw (RuntimeException) target;
            }
            throw new ExcelException("Failed to obtain request InputStream: " + target.getMessage());
        } catch (IllegalAccessException e) {
            throw new ExcelException("Failed to access request getInputStream: " + e.getMessage());
        }
    }

    private static ResponseMethods resolveResponse(Object response) {
        if (response == null) {
            throw new IllegalArgumentException("HttpServletResponse must not be null");
        }
        return RESPONSE_CACHE.computeIfAbsent(response.getClass(), ResponseMethods::new);
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getTargetException();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new ExcelException("Servlet response invocation failed: " + cause.getMessage());
        } catch (IllegalAccessException e) {
            throw new ExcelException("Servlet response method access failed: " + e.getMessage());
        }
    }

    /**
     * 优先从目标类实现的 public 接口中查找方法，避免容器内部包级私有实现类在 JDK 17+ 触发 IllegalAccessException
     */
    private static Method findPublicMethod(Class<?> clazz, String methodName, Class<?>... paramTypes) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            Method ifaceMethod = findOnInterfaces(current.getInterfaces(), methodName, paramTypes);
            if (ifaceMethod != null) {
                return ifaceMethod;
            }
            current = current.getSuperclass();
        }
        try {
            Method method = clazz.getMethod(methodName, paramTypes);
            if (!Modifier.isPublic(clazz.getModifiers())) {
                method.setAccessible(true);
            }
            return method;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(
                    "Type [" + clazz.getName() + "] is not a valid Servlet request/response (missing method " + methodName + ")", e);
        }
    }

    private static Method findOnInterfaces(Class<?>[] interfaces, String methodName, Class<?>... paramTypes) {
        for (Class<?> iface : interfaces) {
            if (Modifier.isPublic(iface.getModifiers())) {
                try {
                    return iface.getMethod(methodName, paramTypes);
                } catch (NoSuchMethodException ignored) {
                }
            }
            Method nested = findOnInterfaces(iface.getInterfaces(), methodName, paramTypes);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private static final class ResponseMethods {
        final Method setContentType;
        final Method setCharacterEncoding;
        final Method setHeader;
        final Method getOutputStream;

        ResponseMethods(Class<?> responseClass) {
            this.setContentType = findPublicMethod(responseClass, "setContentType", String.class);
            this.setCharacterEncoding = findPublicMethod(responseClass, "setCharacterEncoding", String.class);
            this.setHeader = findPublicMethod(responseClass, "setHeader", String.class, String.class);
            this.getOutputStream = findPublicMethod(responseClass, "getOutputStream");
        }
    }
}
