#version 330

layout(std140) uniform Horizon {
    mat4 View;
    mat4 Proj;
    vec4 CentreRadius;
    vec4 AxisSize;
    vec4 HotTime;
    vec4 Effect;
};
