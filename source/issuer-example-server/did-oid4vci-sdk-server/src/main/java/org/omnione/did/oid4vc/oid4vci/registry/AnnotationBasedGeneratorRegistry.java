/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.omnione.did.oid4vc.oid4vci.registry;

import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcFormat;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.springframework.aop.support.AopUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AnnotationBasedGeneratorRegistry implements GeneratorRegistry {

    private final Map<String, VcGenerator> generatorsByFormat;

    public AnnotationBasedGeneratorRegistry(List<VcGenerator> generators) {
        this.generatorsByFormat = new LinkedHashMap<>();

        for (VcGenerator generator : generators) {
            Class<?> targetClass = AopUtils.getTargetClass(generator);
            VcFormat annotation = targetClass.getAnnotation(VcFormat.class);
            if (annotation == null) {
                continue;
            }
            VcGenerator previous = generatorsByFormat.put(annotation.value(), generator);
            if (previous != null) {
                throw new IllegalStateException("Multiple VcGenerator beans are registered for format: " + annotation.value());
            }
        }
    }

    @Override
    public VcGenerator getByFormat(String format) throws OID4VCIException {
        VcGenerator generator = generatorsByFormat.get(format);
        if (generator == null) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_UNSUPPORTED_FORMAT,
                    "No VcGenerator is registered for format: " + format);
        }
        return generator;
    }
}
