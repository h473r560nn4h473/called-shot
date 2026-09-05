package com.calledshot.location.dto;

/** 좌표와 화면에 "~ 기준"으로 보여줄 이름. */
public record GeocodeResponse(double lat, double lng, String label) {
}
